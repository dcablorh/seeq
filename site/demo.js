(() => {
  'use strict';
  const photos = [
    {id:'rain', title:'White umbrella in the rain', terms:'umbrella rain rainy white weather umbrella wet rainy street', color:'#adcfe7', ink:'#263846', art:'<path fill="#729bad" d="M0 100q61-21 120 3t120-8v45H0z"/><path fill="#fff" stroke="#263846" stroke-width="3" d="M65 72q49-63 98 0z"/><path fill="none" stroke="#263846" stroke-width="3" d="M114 72v35q0 9 9 9"/><path stroke="#647f91" stroke-width="2" d="m32 18-8 17m36-10-8 17m128-16-9 17m31 0-8 17m14 18-8 17"/>'},
    {id:'car', title:'Blue car at night', terms:'blue car night automobile vehicle evening headlights road', color:'#283753', ink:'#c8d7ed', art:'<circle cx="189" cy="29" r="13" fill="#fff0c7"/><path fill="#131e2e" d="M0 104h240v36H0z"/><path fill="#64afe3" stroke="#131e2e" stroke-width="3" d="M50 86l18-4 18-24h62l20 24 17 7v19H48z"/><path fill="#c6eaff" d="M83 82l13-18h46l14 18z"/><circle cx="78" cy="108" r="12" fill="#17202f" stroke="#91a4bc" stroke-width="3"/><circle cx="153" cy="108" r="12" fill="#17202f" stroke="#91a4bc" stroke-width="3"/><path d="M180 92h12" stroke="#fff0c7" stroke-width="5" stroke-linecap="round"/>'},
    {id:'trail', title:'Mountains at sunset', terms:'mountain mountains hiking trail sunset peaks hills orange forest travel', color:'#f4ceb5', ink:'#493e42', art:'<circle cx="165" cy="35" r="19" fill="#fff1d7"/><path d="m0 116 65-63 39 38 54-61 82 84v26H0z" fill="#a46f70"/><path d="m0 123 62-38 56 31 32-18 90 29v13H0z" fill="#704f58"/><path d="M108 140q6-19 33-29" stroke="#fbdac6" fill="none" stroke-width="3" stroke-linecap="round"/>'},
    {id:'paper', title:'Saved ticket screenshot', terms:'screenshot ticket paper receipt booking document pass', color:'#ece7df', ink:'#53463f', art:'<path fill="#fff" stroke="#ac9e8c" stroke-width="2" d="M77 25h87v94l-10-7-11 7-10-7-11 7-11-7-11 7-11-7-12 7z"/><path d="M92 44h56M92 56h47M92 70h55M92 92h29m12 0h13" stroke="#66574b" stroke-width="3" stroke-linecap="round"/><circle cx="151" cy="103" r="10" fill="#ffeab9"/>'}
  ];
  const search = document.querySelector('#sample-search'), query = document.querySelector('#query');
  const tiles = document.querySelector('#tiles'), status = document.querySelector('#status');
  const modes = [...document.querySelectorAll('[data-mode]')];
  const bin = document.querySelector('#bin'), discarded = document.querySelector('#discarded');
  const selected = new Set();
  let mode = 'search';
  function ranked(q) {
    const terms = q.toLowerCase().match(/[a-z0-9]+/g)?.filter(t => !['a','at','in','on','the','and','with','of'].includes(t)) ?? [];
    const result = photos.filter(photo => !selected.has(photo.id));
    if (!terms.length) return result;
    return result.map(photo => ({photo, score:terms.filter(t => photo.terms.split(' ').includes(t)).length}))
      .filter(item => item.score > 0).sort((a,b) => b.score-a.score).map(item => item.photo);
  }
  function action(label, callback) {
    const button = document.createElement('button');
    button.type = 'button'; button.textContent = label; button.addEventListener('click', callback);
    return button;
  }
  function render(notice = '') {
    document.querySelector('#demo-options').hidden = mode !== 'search';
    modes.forEach(button => button.setAttribute('aria-pressed', String(button.dataset.mode === mode)));
    const visible = ranked(mode === 'search' ? query.value : '');
    tiles.replaceChildren(...visible.map(photo => {
      const card = document.createElement('article');
      card.className = 'tile';
      // Only the fixed illustration constants above are HTML. Query text is never interpolated here.
      card.innerHTML = '<svg aria-hidden="true" viewBox="0 0 240 140"><path fill="' + photo.color + '" d="M0 0h240v140H0z"/>' + photo.art + '</svg>';
      const title = document.createElement('p'); title.textContent = photo.title; card.append(title);
      if (mode === 'cleanup') card.append(action('Move to bin', () => {
        selected.add(photo.id); render(photo.title + ' moved to the sample bin.');
        (tiles.querySelector('button') || discarded.querySelector('button') || modes[1]).focus();
      }));
      return card;
    }));
    const items = photos.filter(p => selected.has(p.id));
    bin.hidden = mode !== 'cleanup';
    if (!items.length) {
      const empty = document.createElement('p'); empty.textContent = 'The sample bin is empty.'; discarded.replaceChildren(empty);
    } else discarded.replaceChildren(...items.map(photo => {
      const row = document.createElement('div'); row.className = 'bin-row';
      const title = document.createElement('span'); title.textContent = photo.title;
      row.append(title, action('Restore', () => {
        selected.delete(photo.id); render(photo.title + ' restored to the sample roll.');
        (discarded.querySelector('button') || tiles.querySelector('button') || modes[1]).focus();
      })); return row;
    }));
    const fallback = mode === 'cleanup'
      ? visible.length + ' sample photos to review. Changes only affect this demo.'
      : visible.length ? visible.length + ' sample ' + (visible.length === 1 ? 'match' : 'matches') : 'No sample matches. Try umbrella, blue car, or mountains.';
    status.textContent = notice || fallback;
  }
  search.addEventListener('submit', event => { event.preventDefault(); render(); });
  query.addEventListener('search', () => render());
  document.querySelectorAll('[data-query]').forEach(chip => chip.addEventListener('click', () => { query.value = chip.dataset.query; render(); }));
  modes.forEach(button => button.addEventListener('click', () => { mode = button.dataset.mode; render(); }));
  render();
})();
