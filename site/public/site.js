// The pages work without this file. It adds the people filter and marks where you are in the guide.
document.documentElement.classList.add('js');
{const box=document.getElementById('find');
 if(box){const chips=[...document.querySelectorAll('.chips button')],items=[...document.querySelectorAll('.who-list>li')],groups=[...document.querySelectorAll('.group')],count=document.getElementById('count');let kind='all';
  const run=()=>{const words=box.value.toLowerCase().split(/\s+/).filter(Boolean);let n=0;
   for(const li of items){const t=li.textContent.toLowerCase(),on=(kind==='all'||li.dataset.k===kind)&&words.every(w=>t.includes(w));li.hidden=!on;n+=on;}
   for(const g of groups)g.hidden=!g.querySelector('.who-list>li:not([hidden])');
   count.textContent=n?`Showing ${n} of ${items.length}`:'Nothing matches. Try one shorter word, or choose Everything.';};
  box.addEventListener('input',run);
  for(const c of chips)c.addEventListener('click',()=>{kind=c.dataset.k;chips.forEach(x=>x.setAttribute('aria-pressed',x===c));run();});
  run();}
 const toc=document.querySelector('.toc');
 if(toc&&'IntersectionObserver'in window){const links=new Map([...toc.querySelectorAll('a')].map(a=>[a.hash.slice(1),a]));
  const io=new IntersectionObserver(es=>{for(const e of es)if(e.isIntersecting){links.forEach(a=>a.removeAttribute('aria-current'));links.get(e.target.id)?.setAttribute('aria-current','true');}},{rootMargin:'-20% 0px -70% 0px'});
  links.forEach((a,id)=>{const el=document.getElementById(id);if(el)io.observe(el);});}
 // A plain Play button, so the browser's controls don't cover the picture before it starts.
 for(const v of document.querySelectorAll('.vid video')){const b=document.createElement('button');b.type='button';b.className='play';b.textContent='Play';b.setAttribute('aria-label','Play: '+v.getAttribute('aria-label'));v.controls=false;v.after(b);
  b.addEventListener('click',()=>{v.controls=true;v.play().catch(()=>{});v.focus();});v.addEventListener('play',()=>{v.controls=true;b.remove();},{once:true});}
 // One video at a time.
 const vids=[...document.querySelectorAll('video')];for(const v of vids)v.addEventListener('play',()=>vids.forEach(o=>o!==v&&o.pause()));}
