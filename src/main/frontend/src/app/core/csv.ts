/** A CSV field: wrapped in double quotes, inner quotes doubled, when it holds a comma, quote or line break. */
export function csvField(value: string): string {
  return /[",\r\n]/.test(value) ? '"' + value.replace(/"/g, '""') + '"' : value;
}

/** Downloads `lines` (each a row of fields) as a CSV file named `filename`, each line ending in a newline. */
export function downloadCsv(lines: string[][], filename: string): void {
  const csv = lines.map((row) => row.map(csvField).join(',') + '\n').join('');
  const url = URL.createObjectURL(new Blob([csv], { type: 'text/csv' }));
  const link = document.createElement('a');
  link.href = url;
  link.download = filename;
  document.body.appendChild(link);
  link.click();
  link.remove();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}
