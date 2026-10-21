import { expect, test, type Page } from '@playwright/test';
import { appEnvironment } from '../src/app/core/config/app-environment';
import { user, preferences, match, page as paged } from '../src/app/core/models/integration-fixtures.spec-helper';

const api=appEnvironment.apiBaseUrl;
const unexpected=new WeakMap<Page,string[]>();
test.beforeEach(async({page})=>{
  const missing:string[]=[]; unexpected.set(page,missing);
  await page.route(`${api}/**`,route=>{ missing.push(`${route.request().method()} ${new URL(route.request().url()).pathname}`);return route.fulfill({status:501}); });
  await page.routeWebSocket('ws://localhost:8080/**',socket=>{missing.push('WS inesperado');socket.close();});
  await page.addInitScript(()=>{
    localStorage.setItem('musicmatch.session',JSON.stringify({token:'synthetic-access',refreshToken:'synthetic-refresh',userId:7,role:'USER'}));
    // Sensor completamente falso: no solicita permisos ni ubicación del dispositivo.
    const state={reads:0,mode:'success',success:undefined as PositionCallback|undefined};
    Object.assign(window,{sensor031:state});
    Object.defineProperty(navigator,'geolocation',{configurable:true,value:{getCurrentPosition:(ok:PositionCallback,bad:PositionErrorCallback,options:PositionOptions)=>{
      state.reads++; if(options.maximumAge!==0 || options.enableHighAccuracy!==false || !options.timeout) throw Error('Opciones inseguras');
      if(state.mode==='deny') bad({code:1} as GeolocationPositionError);
      else if(state.mode==='pending') state.success=ok;
      else ok({coords:{latitude:12.345678,longitude:-76.543219}} as GeolocationPosition);
    }}});
  });
  await page.route(`${api}/users/id/7`,r=>r.fulfill({json:user()}));
  await page.route(`${api}/preferences/id/7`,r=>r.fulfill({json:preferences()}));
  await page.route(`${api}/users/bannedlist/7`,r=>r.fulfill({json:[]}));
});
test.afterEach(async({page})=>expect(unexpected.get(page)).toEqual([]));
async function noExposure(page:Page) {
  expect(await page.locator('body').innerText()).not.toContain('12.345678');
  const storage=await page.evaluate(()=>JSON.stringify({local:{...localStorage},session:{...sessionStorage}}));
  expect(storage).not.toMatch(/latitude|longitude|12\.345678|-76\.543219/);
}
test('API y sensor falsos: consentimiento→actualizar→retirar, revisión antes de cada captura',async({page})=>{
  let available=false, revision=0, writes=0, reads=0;
  const tag=()=>`"123e4567-e89b-12d3-a456-${String(revision).padStart(12,'0')}"`;
  await page.route(`${api}/users/7/location`,async route=>{
    const method=route.request().method();
    if(method==='DELETE'){available=false;revision++;return route.fulfill({status:204,headers:{'Cache-Control':'no-store'}});}
    if(method==='PUT'){
      expect(reads).toBe(writes+1);expect(route.request().headers()['if-match']).toBe(tag());
      expect(route.request().postDataJSON()).toEqual({latitude:12.345678,longitude:-76.543219,consent:true});
      available=true;revision++;writes++;
    } else reads++;
    return route.fulfill({headers:{ETag:tag(),'Access-Control-Expose-Headers':'ETag','Cache-Control':'no-store'},json:{available,receivedAt:available?'2026-10-21T00:00:00Z':null,expiresAt:available?'2026-11-20T00:00:00Z':null}});
  });
  await page.goto('/profile');
  expect(reads).toBe(0); expect(await page.evaluate(()=>(window as any).sensor031.reads)).toBe(0);
  await page.getByRole('button',{name:'Consentir y usar mi ubicación para nuevos matches'}).click();
  await expect(page.getByText('Ubicación disponible confirmada.')).toBeVisible();expect(writes).toBe(1);
  await page.getByRole('button',{name:'Consentir y actualizar ubicación'}).click();
  await expect.poll(()=>writes).toBe(2);
  await page.getByRole('button',{name:'Retirar y eliminar ubicación'}).click();
  await expect(page.getByText('Ubicación retirada y eliminada.')).toBeVisible();expect(available).toBe(false);
  expect(await page.evaluate(()=>(window as any).sensor031.reads)).toBe(2);await noExposure(page);
});
test('denegación, conflicto412 y GPS pendiente tras retirada nunca reenvían ni anuncian éxito',async({page})=>{
  let writes=0;
  await page.route(`${api}/users/7/location`,route=>{
    if(route.request().method()==='DELETE')return route.fulfill({status:204});
    if(route.request().method()==='PUT'){writes++;return route.fulfill({status:412,json:{code:'LOCATION_REVISION_CONFLICT'}});}
    return route.fulfill({headers:{ETag:'"123e4567-e89b-12d3-a456-426614174000"','Access-Control-Expose-Headers':'ETag'},json:{available:false,receivedAt:null,expiresAt:null}});
  });
  await page.goto('/profile');await page.evaluate(()=>(window as any).sensor031.mode='deny');
  await page.getByRole('button',{name:'Consentir y usar mi ubicación para nuevos matches'}).click();
  await expect(page.getByRole('alert')).toContainText('Permiso denegado');expect(writes).toBe(0);
  await page.evaluate(()=>(window as any).sensor031.mode='success');
  await page.getByRole('button',{name:'Consentir y usar mi ubicación para nuevos matches'}).click();
  await expect(page.getByRole('alert')).toContainText('nueva captura explícita');expect(writes).toBe(1);
  await page.evaluate(()=>(window as any).sensor031.mode='pending');
  await page.getByRole('button',{name:'Consentir y usar mi ubicación para nuevos matches'}).click();
  await expect(page.getByText('Esperando una lectura del navegador...')).toBeVisible();
  await page.getByRole('button',{name:'Retirar y eliminar ubicación'}).click();
  await expect(page.getByText('Ubicación retirada y eliminada.')).toBeVisible();
  await page.evaluate(()=>(window as any).sensor031.success({coords:{latitude:12.345678,longitude:-76.543219}}));
  expect(writes).toBe(1);await noExposure(page);
});
for(const code of ['LOCATION_REQUIRED','DISTANCE_REQUIRED']) test(`${code} conserva relación previa y enlaza perfil sin activar sensor`,async({page})=>{
  const message=code==='LOCATION_REQUIRED'?'Actualiza tu ubicación en tu perfil.':'Elige un radio en tu perfil.';
  await page.route(`${api}/generatematches/7`,r=>r.fulfill({status:409,json:{code,message}}));
  await page.route(`${api}/matches/users/7?*`,r=>r.fulfill({json:paged([match(21)])}));
  await page.goto('/matches');await expect(page.locator('article')).toHaveCount(1);
  await expect(page.getByRole('alert')).toContainText(message);
  await page.getByRole('link',{name:'Actualizar ubicación o elegir radio en mi perfil'}).click();
  await expect(page.getByRole('heading',{name:'Ubicación privada'})).toBeVisible();
  expect(await page.evaluate(()=>(window as any).sensor031.reads)).toBe(0);await noExposure(page);
});
