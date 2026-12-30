// Our own drawings: two elderly robots, a living room and the small icons.
// Run through build.mjs. Nothing here is traced from anyone's artwork.
import {writeFileSync, mkdirSync} from 'node:fs';
const K='#1c2530', G='#94bf62', GD='#76a146', GL='#b4d78a', PLUM='#8e2f4f', PLUMD='#6f2039', GOLD='#efb93c', CREAM='#fff6e2', GREY='#d9dde2', GREYD='#b4bcc6', PINK='#f3a3ad', BLUE='#0b3d91', WOOD='#b98a4e', WOODD='#94692f', TEAL='#2f7f7a';
const S=`stroke="${K}" stroke-width="7" stroke-linejoin="round" stroke-linecap="round"`;
const s=(w=5)=>`stroke="${K}" stroke-width="${w}" stroke-linejoin="round" stroke-linecap="round"`;
export const svg=(vb,body,title)=>`<svg xmlns="http://www.w3.org/2000/svg" viewBox="${vb}"${title?` role="img" aria-label="${title}"`:''}>${body}</svg>\n`;

const glasses=(rim)=>`<g fill="#ffffff" fill-opacity=".55" stroke="${rim}" stroke-width="9"><circle cx="156" cy="152" r="34"/><circle cx="244" cy="152" r="34"/><path d="M190 146q10-9 20 0" fill="none"/></g>
<circle cx="160" cy="155" r="10" fill="${K}"/><circle cx="240" cy="155" r="10" fill="${K}"/><circle cx="164" cy="151" r="3.4" fill="#fff"/><circle cx="244" cy="151" r="3.4" fill="#fff"/>`;
const dome=`<path d="M84 196C84 118 134 74 200 74s116 44 116 122q0 16-16 16H100q-16 0-16-16Z" fill="${G}" ${S}/><path d="M104 190c0-58 34-90 78-97-60-4-84 44-84 97q0 6 6 6Z" fill="${GL}"/>`;
const smile=`<circle cx="118" cy="188" r="11" fill="${PINK}"/><circle cx="282" cy="188" r="11" fill="${PINK}"/><path d="M182 190q18 15 36 0" fill="none" ${s(6)}/>`;

// The knitter: a bun with two knitting needles for antennae.
export const knitHead=`<g>
<g stroke-linecap="round"><path d="M206 78 138 12M194 78l68-66" stroke="${K}" stroke-width="13"/><path d="M206 78 138 12M194 78l68-66" stroke="${GOLD}" stroke-width="6"/></g>
<circle cx="136" cy="12" r="10" fill="${PLUM}" ${s(5)}/><circle cx="264" cy="12" r="10" fill="${PLUM}" ${s(5)}/>
<circle cx="200" cy="58" r="33" fill="${GREY}" ${S}/><path d="M180 48q20-14 40 4M176 62q24-14 48 2M186 76q14-8 28 0" fill="none" stroke="${GREYD}" stroke-width="5" stroke-linecap="round"/>
${dome}
<path d="M112 122C132 84 166 72 200 72s68 12 88 50c-26-16-54-24-88-24s-62 8-88 24Z" fill="${GREY}" ${s(6)}/>
<path d="M150 98q22-12 46-12M250 98q-20-10-40-12" fill="none" stroke="${GREYD}" stroke-width="5" stroke-linecap="round"/>
${glasses(PLUM)}<g class="lid" opacity="0"><circle cx="160" cy="155" r="13" fill="#cfe2b8"/><circle cx="240" cy="155" r="13" fill="#cfe2b8"/><path d="M148 156q12 8 24 0M228 156q12 8 24 0" fill="none" ${s(5)}/></g>${smile}</g>`;
// The whittler: a flat cap with the antennae poking through, and a moustache.
export const capHead=`<g>
<g stroke-linecap="round"><path d="M148 84 122 36M252 84l26-48" stroke="${K}" stroke-width="15"/><path d="M148 84 122 36M252 84l26-48" stroke="${G}" stroke-width="5"/></g>
${dome}
<path d="M92 122c4-46 52-68 108-68s104 20 112 66c-30-10-66-14-108-14s-82 4-112 16Z" fill="#8a7a63" ${S}/><path d="M78 126c40-22 196-28 226-6 8 8-2 14-14 12-66-10-134-8-198 6-14 2-24-4-14-12Z" fill="#6d5e4a" ${s(6)}/>
<path d="M132 82l20 22M176 66l14 34M224 64l-6 36M268 78l-20 24" stroke="#a5947b" stroke-width="4" stroke-linecap="round"/>
${glasses(K)}<circle cx="112" cy="190" r="10" fill="${PINK}"/><circle cx="288" cy="190" r="10" fill="${PINK}"/>
<path d="M200 184c-10-10-34-8-44 4-6 8-16 8-22 2 4 20 48 26 66 8 18 18 62 12 66-8-6 6-16 6-22-2-10-12-34-14-44-4Z" fill="#fff" ${s(5)}/></g>`;

const cable=(x)=>`<path d="M${x} 262q9 9 0 18t0 18 0 18 0 18 0 18 0 18 0 18" fill="none" stroke="${PLUMD}" stroke-width="5" stroke-linecap="round"/>`;
const slipper=(x,f=1)=>`<g transform="translate(${x} 470) scale(${f} 1)"><path d="M-30 26q-6-40 22-42 18 0 26 16 34 0 38 26Z" fill="${PINK}" ${S}/><circle cx="18" cy="2" r="12" fill="#fff" ${s(5)}/></g>`;
const mug=(x,y)=>`<g transform="translate(${x} ${y})"><path d="M44 14h14q12 0 12 14t-12 14H42" fill="none" ${S}/><path d="M0 0h46v44q0 12-12 12H12Q0 56 0 44Z" fill="${CREAM}" ${S}/><path d="M23 40c-22-14-8-28 0-18 8-10 22 4 0 18Z" fill="${PLUM}"/><path d="M12-14q-8-10 0-20t0-20M32-14q-8-10 0-20t0-20" fill="none" stroke="${GREYD}" stroke-width="5" stroke-linecap="round"/></g>`;
const arm=(d,c)=>`<path d="${d}" fill="none" stroke="${K}" stroke-width="54" stroke-linecap="round"/><path d="${d}" fill="none" stroke="${c}" stroke-width="40" stroke-linecap="round"/>`;
export const knitter=`<g>
<rect x="136" y="404" width="44" height="76" rx="18" fill="${G}" ${S}/><rect x="220" y="404" width="44" height="76" rx="18" fill="${G}" ${S}/>${slipper(150,-1)}${slipper(250)}
<g class="wave">${arm('M106 252 50 176',G)}${arm('M106 252 66 198',PLUM)}</g>
<path d="M92 238q0-16 16-16h184q16 0 16 16v156q0 30-30 30H122q-30 0-30-30Z" fill="${G}" ${S}/>
<path d="M92 238q0-16 16-16h44l42 80v122h-72q-30 0-30-30Z" fill="${PLUM}" ${S}/><path d="M308 238q0-16-16-16h-44l-42 80v122h72q30 0 30-30Z" fill="${PLUM}" ${S}/>
${cable(116)}${cable(284)}
<circle cx="180" cy="322" r="8" fill="${GOLD}" ${s(4)}/><circle cx="180" cy="356" r="8" fill="${TEAL}" ${s(4)}/><circle cx="180" cy="390" r="8" fill="${CREAM}" ${s(4)}/>
<path d="M226 356h52v36q0 12-12 12h-28q-12 0-12-12Z" fill="${PLUMD}" ${s(5)}/><path d="M238 356v-22q0-6 6-6h14q6 0 6 6v22" fill="#2d3947" ${s(5)}/><circle cx="251" cy="341" r="4" fill="#ff6a55"/>
<path d="M288 246q38 6 40 50 0 30-22 46" fill="none" stroke="${K}" stroke-width="58" stroke-linecap="round"/><path d="M288 246q38 6 40 50 0 30-22 46" fill="none" stroke="${PLUM}" stroke-width="44" stroke-linecap="round"/>
${mug(276,320)}<circle cx="284" cy="350" r="20" fill="${G}" ${S}/>
${knitHead}
<path d="M112 160q-26 46 4 78M288 160q26 46-4 78" fill="none" stroke="${GOLD}" stroke-width="5" stroke-dasharray="1 9" stroke-linecap="round"/></g>`;
const wand=(x,y,r)=>`<g transform="translate(${x} ${y}) rotate(${r})"><rect x="-13" y="-70" width="26" height="86" rx="9" fill="#fff" ${s(6)}/><circle cx="0" cy="-52" r="6" fill="${BLUE}"/><path d="M-4-32H4M-4-20H4" stroke="${GREYD}" stroke-width="4" stroke-linecap="round"/></g>`;
export const whittler=`<g>
<rect x="136" y="404" width="44" height="76" rx="18" fill="#5b6b7c" ${S}/><rect x="220" y="404" width="44" height="76" rx="18" fill="#5b6b7c" ${S}/>
<g transform="translate(150 470) scale(-1 1)"><path d="M-30 26q-6-36 22-38 18 0 26 14 34 0 38 24Z" fill="${WOOD}" ${S}/></g><g transform="translate(250 470)"><path d="M-30 26q-6-36 22-38 18 0 26 14 34 0 38 24Z" fill="${WOOD}" ${S}/></g>
${wand(362,160,16)}${arm('M294 252 354 172',G)}${arm('M294 252 338 194',CREAM)}
<g><rect x="50" y="240" width="50" height="136" rx="25" fill="${G}" ${S}/><path d="M50 318v-53a25 25 0 0 1 50 0v53q-25 10-50 0Z" fill="${CREAM}" ${S}/></g>
<path d="M92 238q0-16 16-16h184q16 0 16 16v156q0 30-30 30H122q-30 0-30-30Z" fill="${CREAM}" ${S}/>
<path d="M92 344h216v50q0 30-30 30H122q-30 0-30-30Z" fill="#5b6b7c" ${S}/><path d="M138 224v122M262 224v122" stroke="${K}" stroke-width="24"/><path d="M138 224v122M262 224v122" stroke="#c8443a" stroke-width="12"/><circle cx="138" cy="352" r="9" fill="${GOLD}" ${s(4)}/><circle cx="262" cy="352" r="9" fill="${GOLD}" ${s(4)}/>
<path d="M200 242l-34-18v36Zm0 0 34-18v36Z" fill="${TEAL}" ${s(6)}/><circle cx="200" cy="242" r="9" fill="${TEAL}" ${s(5)}/><circle cx="200" cy="286" r="5" fill="${K}"/><circle cx="200" cy="318" r="5" fill="${K}"/>
${capHead}</g>`;

// Small icons, all 120 x 120.
const ic={
 aim:`<rect x="38" y="8" width="44" height="104" rx="14" fill="#2d3947" ${s()}/><circle cx="60" cy="48" r="17" fill="#ff6a55" ${s()}/><path d="M53 48h14M60 41v14" stroke="#fff" stroke-width="5" stroke-linecap="round"/><path d="M50 78h20M50 90h20M50 24h20" stroke="#8494a5" stroke-width="5" stroke-linecap="round"/><path d="M18 34 8 28M16 50H4M102 34l10-6M104 50h12" ${s()} fill="none"/>`,
 built:`<rect x="14" y="36" width="92" height="56" rx="16" fill="#fff" ${s()}/><path d="M28 92v12M92 92v12" ${s(7)}/><circle cx="44" cy="62" r="17" fill="#bfe3ff" stroke="${PLUM}" stroke-width="6"/><circle cx="80" cy="62" r="17" fill="#bfe3ff" stroke="${PLUM}" stroke-width="6"/><path d="M61 60h3" stroke="${PLUM}" stroke-width="6"/><circle cx="46" cy="64" r="5" fill="${K}"/><circle cx="78" cy="64" r="5" fill="${K}"/><path d="M54 84q7 5 14 0" fill="none" ${s(4)}/><path d="M36 26q8-14 24-14t24 14" fill="none" stroke="${GOLD}" stroke-width="6" stroke-linecap="round"/>`,
 next:`<path d="M20 100 92 14M100 100 34 14" stroke="${K}" stroke-width="10" stroke-linecap="round"/><path d="M20 100 92 14M100 100 34 14" stroke="${GOLD}" stroke-width="4" stroke-linecap="round"/><circle cx="60" cy="68" r="36" fill="#d8566a" ${s()}/><path d="M32 52q30-10 58 16M27 68q30-8 52 28M44 36q30 4 46 46M36 92q4-30 40-56" fill="none" stroke="#a63349" stroke-width="4.5" stroke-linecap="round"/><path d="M84 96q14 14 30 8" fill="none" stroke="#d8566a" stroke-width="5" stroke-linecap="round"/>`,
 kit:`<path d="M6 74q0-16 16-16h76q16 0 16 16v14q0 14-16 14H22Q6 102 6 88Z" fill="#fff" ${s()}/><path d="M8 84h104M60 58v26" stroke="${GREYD}" stroke-width="4"/><path d="M24 58q-4-40 14-42 18 2 14 42Z" fill="${PINK}" ${s()}/><path d="M32 58q-2-18 6-18t6 18Z" fill="${PLUMD}" ${s(3)}/><circle cx="38" cy="24" r="7" fill="#fff" ${s(4)}/><path d="M68 58q-4-40 14-42 18 2 14 42Z" fill="${PINK}" ${s()}/><path d="M76 58q-2-18 6-18t6 18Z" fill="${PLUMD}" ${s(3)}/><circle cx="82" cy="24" r="7" fill="#fff" ${s(4)}/>`,
 worry:`<path d="M40 52V36q0-22 20-22t20 22v16" fill="none" stroke="${K}" stroke-width="16"/><path d="M40 52V36q0-22 20-22t20 22v16" fill="none" stroke="${GREY}" stroke-width="7"/><rect x="22" y="48" width="76" height="60" rx="14" fill="${TEAL}" ${s()}/><path d="M24 64l9 8 9-8 9 8 9-8 9 8 9-8 9 8 9-8M24 96l9-8 9 8 9-8 9 8 9-8 9 8 9-8 9 8" fill="none" stroke="${CREAM}" stroke-width="4.5" stroke-linejoin="round"/><circle cx="60" cy="80" r="6" fill="${K}"/><path d="M48 14q12-14 24 0" fill="none" stroke="#d8566a" stroke-width="6" stroke-linecap="round"/><circle cx="60" cy="8" r="7" fill="#d8566a" ${s(4)}/>`,
 read:`<path d="M34 30 28 10l18 12M86 30l6-20-18 12" fill="${WOOD}" ${s()}/><path d="M24 58q0-38 36-38t36 38v22H24Z" fill="${WOOD}" ${s()}/><circle cx="45" cy="50" r="15" fill="#fff" stroke="${K}" stroke-width="5"/><circle cx="75" cy="50" r="15" fill="#fff" stroke="${K}" stroke-width="5"/><circle cx="47" cy="54" r="5" fill="${K}"/><circle cx="73" cy="54" r="5" fill="${K}"/><path d="m55 64 5 8 5-8Z" fill="${GOLD}" ${s(3)}/><path d="M8 76q28-8 52 6 24-14 52-6v32q-28-8-52 6-24-14-52-6Z" fill="#fff" ${s()}/><path d="M60 82v32M20 88q16-2 28 4M20 98q16-2 28 4M100 88q-16-2-28 4M100 98q-16-2-28 4" fill="none" ${s(4)}/>`,
 people:`<path d="M34 56q0-28 28-28t28 28v18q0 26-28 26T34 74Z" fill="${BLUE}" ${s()}/><path d="M36 58q-22-6-24 8 2 16 26 22" fill="none" ${s(7)}/><path d="M88 52q10-2 22-22" fill="none" stroke="${K}" stroke-width="14" stroke-linecap="round"/><path d="M88 52q10-2 22-22" fill="none" stroke="${BLUE}" stroke-width="5" stroke-linecap="round"/><path d="M44 30h36" ${s(7)}/><circle cx="62" cy="20" r="7" fill="${GOLD}" ${s(4)}/><circle cx="52" cy="60" r="4.5" fill="#fff"/><circle cx="74" cy="60" r="4.5" fill="#fff"/><path d="M54 74q9 8 18 0" fill="none" stroke="#fff" stroke-width="4.5" stroke-linecap="round"/><path d="M40 104h44" ${s(7)}/>`,
 far:`<path d="M30 92c0 24 30 22 34 6s24-18 28-10" fill="none" stroke="#d8566a" stroke-width="6" stroke-linecap="round"/><path d="M8 92V52l22-22 22 22v40Z" fill="${CREAM}" ${s()}/><path d="M23 92V70h14v22" fill="${PLUM}" ${s(4)}/><path d="M72 92V20h38v72Z" fill="#bfe3ff" ${s()}/><path d="M84 36h3M96 36h3M84 52h3M96 52h3M84 68h3M96 68h3" stroke="${K}" stroke-width="7"/>`,
fire:`<path d="M60 16c6 18 28 26 28 50a28 28 0 0 1-56 0c0-14 8-20 12-30 4 8 8 10 10 12 6-8 8-20 6-32Z" fill="#e8772e" ${s()}/><path d="M60 58c3 9 12 13 12 23a12 12 0 0 1-24 0c0-9 9-13 12-23Z" fill="#f6c21c"/><path d="M26 104l68-10M26 94l68 10" stroke="#7a4a2b" stroke-width="9" stroke-linecap="round"/>`,
 note:`<rect x="12" y="24" width="96" height="66" rx="8" fill="#fff" ${s()}/><path d="M14 28l46 34 46-34" fill="none" ${s()}/><circle cx="60" cy="68" r="17" fill="#d8566a" ${s()}/><path d="M53 68l5 6 10-11" fill="none" stroke="#fff" stroke-width="5" stroke-linecap="round" stroke-linejoin="round"/><path d="M30 104h60" stroke="${GREYD}" stroke-width="5" stroke-linecap="round"/>`,
 tablet:`<path d="M10 100q12-10 25 0 12-10 25 0 12-10 25 0 12-10 25 0v12H10Z" fill="#fff" ${s(4)}/><rect x="22" y="12" width="76" height="86" rx="10" fill="#2d3947" ${s()}/><rect x="31" y="21" width="58" height="62" rx="3" fill="#bfe3ff"/><path d="M31 73l18-22 14 14 10-10 16 18v10H31Z" fill="${G}"/><circle cx="74" cy="36" r="7" fill="${GOLD}"/>`,
};
export const icons=ic;

// The living room. SHOT is swapped for the real screenshot. Either robot can have the armchair: .b-k or .b-w is shown.
const noLegs=t=>t.replace(/<rect x="136" y="404"[\s\S]*?<\/g><g transform="translate\(250 470\)[\s\S]*?<\/g>/,'');
const shoe=(x,f=1)=>`<g transform="translate(${x} 470) scale(${f} 1)"><path d="M-30 26q-6-36 22-38 18 0 26 14 34 0 38 24Z" fill="${WOOD}" ${S}/></g>`;
export const room=(shot)=>svg('0 0 1000 760',`
<defs><pattern id="wp" width="90" height="90" patternUnits="userSpaceOnUse"><g fill="none" stroke="#a9cfc2" stroke-width="3" stroke-linecap="round"><path d="M22 34v-16M14 24q8 0 8 10 0-10 8-10M67 79V63M59 69q8 0 8 10 0-10 8-10"/></g></pattern>
<linearGradient id="bm" x1="1" y1="1" x2="0" y2="0"><stop offset="0" stop-color="#fffbe0" stop-opacity=".85"/><stop offset="1" stop-color="#fffbe0" stop-opacity=".12"/></linearGradient>
<linearGradient id="fl" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#c99a5f"/><stop offset="1" stop-color="#a97838"/></linearGradient></defs>
<rect width="1000" height="760" fill="#cfe5dc"/><rect width="1000" height="640" fill="url(#wp)"/>
<rect y="622" width="1000" height="22" fill="#fff"/><rect y="640" width="1000" height="6" fill="${K}" opacity=".25"/><rect y="646" width="1000" height="114" fill="url(#fl)"/>
<ellipse cx="420" cy="722" rx="400" ry="34" fill="#c4576b"/><ellipse cx="420" cy="722" rx="360" ry="24" fill="none" stroke="${CREAM}" stroke-width="6" stroke-dasharray="14 12"/>
<rect x="206" y="26" width="764" height="434" rx="6" fill="#fffef4" opacity=".55"/>
<image href="${shot}" x="216" y="36" width="744" height="418" preserveAspectRatio="xMidYMid slice"/>
<path d="M868 566 216 454V36L960 36V454Z" fill="url(#bm)" opacity=".16"/>
<g><path d="M790 616h180M812 616v104M948 616v104" stroke="${K}" stroke-width="22" stroke-linecap="round"/><path d="M790 616h180M812 616v104M948 616v104" stroke="${WOOD}" stroke-width="10" stroke-linecap="round"/>
<path d="M800 612h160l-12 34q-12-12-24 0-12-12-24 0-12-12-24 0-12-12-24 0-12-12-24 0-12-12-24 0Z" fill="#fff" ${s(4)}/>
<rect x="826" y="544" width="104" height="66" rx="20" fill="#fdfdfd" ${s(6)}/><circle cx="866" cy="576" r="19" fill="#bfe3ff" ${s(6)}/><circle cx="860" cy="570" r="6" fill="#fff"/><path d="M900 564h14M900 576h14M900 588h14" stroke="${GREYD}" stroke-width="5" stroke-linecap="round"/></g>
<g><path d="M40 726v-22M330 726v-22" stroke="${WOODD}" stroke-width="20" stroke-linecap="round"/>
<path d="M56 420q0-54 60-54h140q60 0 60 54v240H56Z" fill="${GOLD}" ${S}/><path d="M80 430q2-40 42-40h30" fill="none" stroke="#ffd873" stroke-width="10" stroke-linecap="round"/>
<g transform="translate(20 318) scale(.83)"><g class="b-k">${noLegs(knitter)}</g><g class="b-w">${noLegs(whittler)}</g></g>
<path d="M66 664h240v50H66Z" fill="#dda52a" ${S}/><g transform="translate(20 322) scale(.83)"><path d="M160 400v66M240 400v66" stroke="${K}" stroke-width="56" stroke-linecap="round"/><g class="b-k"><path d="M160 400v66M240 400v66" stroke="${G}" stroke-width="42" stroke-linecap="round"/>${slipper(150,-1)}${slipper(250)}</g><g class="b-w"><path d="M160 400v66M240 400v66" stroke="#5b6b7c" stroke-width="42" stroke-linecap="round"/>${shoe(150,-1)}${shoe(250)}</g></g>
<path d="M14 560q0-32 32-32t32 32v154H14ZM294 580q0-32 32-32t32 32v134h-64Z" fill="${GOLD}" ${S}/></g>
<g><circle cx="470" cy="694" r="30" fill="${TEAL}" ${s(6)}/><path d="M446 682q24-10 48 14M444 698q22-8 40 20M458 670q26 6 36 38" fill="none" stroke="#9fd0c8" stroke-width="4"/><path d="M440 700q-26 24-60 10" fill="none" stroke="${TEAL}" stroke-width="6" stroke-linecap="round"/></g>`,
'An old robot sits in an armchair and waves. A small projector on a side table throws a big, simple home screen onto the wall.');

export function writeArt(dir){mkdirSync(dir,{recursive:true});const w=(n,t)=>writeFileSync(`${dir}/${n}.svg`,t);
 w('knitter',svg('8 -8 384 514',knitter));w('whittler',svg('30 10 370 496',whittler));
 w('knitter-head',svg('66 -6 268 232',knitHead));w('whittler-head',svg('66 20 268 204',capHead));
 w('icon',svg('0 0 512 512',`<rect width="512" height="512" fill="#cfe5dc"/><path d="M0 512V400" stroke="none"/><path d="M96 512q0-150 160-150t160 150Z" fill="none"/><path d="M104 512v-104q0-68 152-68t152 68v104Z" fill="${PLUM}" ${s(8)} transform="translate(0 -14)"/><path d="M192 326l64 100 64-100" fill="${G}" ${s(8)}/><circle cx="256" cy="470" r="10" fill="${GOLD}" ${s(5)}/><g transform="translate(6 62) scale(1.25)">${knitHead}</g>`));
 for(const[k,v]of Object.entries(ic))w('i-'+k,svg('0 0 120 120',v));}
if(process.argv[1]?.endsWith('art.mjs')){writeArt(new URL('../public/art',import.meta.url).pathname);}
