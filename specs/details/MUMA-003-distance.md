# Detalle funcional · Distancia de matching

Spec canónico: `MUSICMATCH`
Referencia histórica: `MUMA-003`

Estado: **Decisión pendiente**

## Situación actual

- La preferencia de distancia se almacena en el perfil de preferencias.
- No existe ubicación del usuario.
- El algoritmo no aplica un filtro geográfico real.

## Decisión requerida

Elegir una sola alternativa:

- Incorporar ubicación, consentimiento y cálculo de distancia.
- Mantener la preferencia solo como dato visual sin usarla para filtrar.
- Retirar la preferencia hasta que exista una implementación geográfica.

## Criterio de cierre

El detalle se cierra cuando la alternativa elegida esté implementada y el contrato frontend/backend deje de sugerir un comportamiento distinto.

Tests, documentación y deploy no son condiciones de cierre.
