/** Clasificación visual del porcentaje recibido; no calcula ni modifica Jaccard. */
export function compatibilityLabel(score: number): string {
  if (score >= 91) return 'Melodías gemelas';
  if (score >= 81) return 'Ritmo perfecto';
  if (score >= 71) return 'Buenos acordes';
  if (score >= 55) return 'Notas similares';
  return 'No desafinan';
}
