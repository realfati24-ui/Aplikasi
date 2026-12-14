export const sk = n => Array(n).fill('<div class="sk"></div>').join('');
export const skeletonRow = n => `<div class="row">${Array(n).fill('<div class="sk card"></div>').join('')}</div>`;
