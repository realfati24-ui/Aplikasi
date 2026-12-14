import { ytId } from './base.js';
export const embedUrl = (id, auto = true) => `https://www.youtube.com/embed/${ytId(id)}?playsinline=1&rel=0&modestbranding=1${auto ? '&autoplay=1' : ''}`;
