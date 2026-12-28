import { compatibilityLabel } from './compatibility-label';

describe('compatibilityLabel presentación de matching', () => {
  it.each([
    [0, 'No desafinan'], [54.99, 'No desafinan'],
    [55, 'Notas similares'], [55.01, 'Notas similares'], [70.99, 'Notas similares'],
    [71, 'Buenos acordes'], [71.01, 'Buenos acordes'], [80.99, 'Buenos acordes'],
    [81, 'Ritmo perfecto'], [81.01, 'Ritmo perfecto'], [90.99, 'Ritmo perfecto'],
    [91, 'Melodías gemelas'], [91.01, 'Melodías gemelas'], [100, 'Melodías gemelas'],
  ] as const)('conserva el rótulo de %s: %s', (score, label) => {
    expect(compatibilityLabel(score)).toBe(label);
  });
});
