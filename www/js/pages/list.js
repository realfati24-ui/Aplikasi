import { route } from '../core/router.js';
import { $, mount } from '../core/dom.js';
import { gql, M, season } from '../core/api.js';
import { LISTS } from '../data/lists.js';
import { topbar, bindBack } from '../ui/topbar.js';
import { pagedGrid } from '../ui/paged.js';
route('/list/:k', ({ params, alive }) => {
  const L = LISTS[params.k];
  if (!L) { location.hash = '#/'; return; }
  mount(`<div class="w">${topbar({ title: L.title, back: true })}<div class="grid" id="rs"></div></div>`);
  bindBack(document);
  const ss = L.args.includes('$s');
  pagedGrid($('#rs'), async p => (await gql(`query($p:Int${ss ? ',$s:MediaSeason,$y:Int' : ''}){Page(page:$p,perPage:24){pageInfo{hasNextPage}media(type:ANIME,isAdult:false,${L.args}){${M}}}}`, { p, ...(ss ? season() : {}) })).Page, alive);
});
