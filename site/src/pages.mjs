import {existsSync} from 'node:fs';
import {room} from './art.mjs';
import {list,kinds,checked} from './people.mjs';
const pub=new URL('../public/',import.meta.url).pathname;
const has=f=>existsSync(pub+f);
const ic=n=>`<img class="ic" src="/art/i-${n}.svg" width="120" height="120" alt="">`;
// A video if we have one, or else the picture. These have sound:
const heard=['goose','ducks','dance','owls','kites','lean','fire'];
const show=(name,alt,cls='')=>has(`media/${name}.mp4`)
 ?`<div class="vid"><video class="${cls}" controls${heard.includes(name)?'':' muted'} loop playsinline preload="none" width="1280" height="720" poster="/media/${name}.webp" aria-label="Short video, ${heard.includes(name)?'with':'no'} sound. ${alt}"><source src="/media/${name}.mp4" type="video/mp4"></video></div>`
 :`<img class="${cls}" src="/img/${name}.webp" width="1280" height="720" loading="lazy" alt="${alt}">`;
const kit=(n,fallback)=>has(`kit/${n}.webp`)?`<img src="/kit/${n}.webp" width="640" height="480" loading="lazy" alt="">`:`<img src="/art/i-${fallback}.svg" width="120" height="120" alt="">`;

const nav=[['/','Home'],['/try','Try it'],['/guide','Guide'],['/people','People'],['/research','Research']];
const heads='<img class="b-k" src="/art/knitter-head.svg" width="268" height="232" alt=""><img class="b-w" src="/art/whittler-head.svg" width="268" height="204" alt="">';
const small=`<p>Last changed 30 December 2026. <a href="https://github.com/slopcouver/grandroid">Our code and findings are on GitHub</a>.</p>
<p>The robots, icons, games and sounds are our own. Android is a trademark of Google LLC. Wii, Wii Fit, Wii Sports, Dance Dance Revolution, Just Dance, iPad, iPhone, AirPlay, FaceTime, YouTube and Tailscale are trademarks of their owners. None of them is connected to this project.</p>`;
export const page=({path,title,desc,body,full})=>`<!doctype html>
<html lang="en-CA"${full?' class="full"':''}><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1,viewport-fit=cover">
<title>${title}</title>
<meta name="robots" content="noindex,nofollow,noarchive">
<meta name="description" content="${desc}">
<meta property="og:title" content="${title}"><meta property="og:description" content="${desc}"><meta property="og:image" content="https://grandroid.ca/img/share.jpg">
<meta name="theme-color" content="#fffdf8">
<link rel="canonical" href="https://grandroid.ca${path}">
<link rel="icon" href="/art/icon.svg" type="image/svg+xml"><link rel="apple-touch-icon" href="/img/touch-icon.png">
<script>/* One robot at a time, swapped on each page load. */{let b=Math.random()<.5?"k":"w";try{b=localStorage.bot==="k"?"w":"k";localStorage.bot=b}catch{}document.documentElement.dataset.bot=b}</script>
<link rel="stylesheet" href="/style.css"><script src="/site.js" defer></script>
</head><body>
<a class="skip" href="#content">Skip to the content</a>
<header class="head"><div class="wrap"><a class="home" href="/">${heads}GranDroid OS</a>
<nav aria-label="Main"><ul class="nav">${nav.map(([u,t])=>`<li><a href="${u}"${u===path?' aria-current="page"':''}>${t}</a></li>`).join('')}</ul></nav></div></header>
<main id="content" tabindex="-1">
${body}
</main>
${full?`<footer class="foot slim"><div id="self" hidden><button type="button" id="auto">Pause autoplay</button><button type="button" id="noise">Sound on</button></div><button type="button" id="aboutroom">About this room</button></footer>`:`<footer class="foot"><div class="wrap"><div class="bot">${heads}</div><div>
${small}
</div></div></footer>`}
</body></html>
`;

export const home=()=>page({path:'/',title:'GranDroid OS: homemade apps and games for older relatives',desc:'A younger relative changes the Android on a cheap projector and fills it with things made for one person.',body:`
<section class="hero"><div class="wrap"><div class="say">
<h1>Homemade apps and games for older relatives</h1>
<p class="lead">We change the Android on cheap HY300 projectors and fill them with things made for one person, like games you play by moving. We’re testing how easy it can be for a younger relative to make them and look after them.</p>
<div class="btns"><a class="btn" href="/guide">Read the guide</a><a class="btn two" href="/try">Try the screen</a></div>
</div><div class="scene">${room('/img/home.webp')}</div></div></section>

<section class="band" id="why"><div class="wrap">
<h2>How a small fix should go</h2>
<div class="duo top" style="margin-top:1.2rem"><p style="margin:0">Anyone who helps with a relative’s technology knows the feeling. You spot something small that would make their day easier. Then come the passwords, the app store, the phone call about which button, and the long wait until your next visit.</p>
<p style="margin:0">We’d like that to be quicker. One relative does the computer work, at their own desk. The person using the screen decides whether they want the change.</p></div>
<ol class="steps">
<li><b>Notice</b>The text is too small, or a game goes too fast.</li>
<li><b>Ask</b>“Would you like that slower?” No is a fine answer.</li>
<li><b>Change it</b>The helper fixes it at their own desk, often with AI tools.</li>
<li><b>Better on the wall</b>It’s there next time the projector is on.</li></ol>
<p class="fine" style="margin-top:2rem">This is the goal. So far we’ve only done it in the same home, and nothing on the screen asks first yet.</p>
</div></section>

<section class="band sage" id="fits"><div class="wrap"><h2>How it fits together</h2>
<div class="map">
<div><img src="/art/i-tablet.svg" width="120" height="120" alt=""><b>The iPad they already have</b><span>It stays exactly as it is. AirPlay puts it on the wall, so nobody has to pass it around.</span></div>
<i>AirPlay</i>
<div class="mid"><img src="/art/i-built.svg" width="120" height="120" alt=""><b>The projector</b><span>Our software, a big picture and a simple remote. Old Wii controllers join over Bluetooth.</span></div>
<i class="back">Private link</i>
<div><img src="/art/i-far.svg" width="120" height="120" alt=""><b>A relative, somewhere else</b><span>Will send new games, photos and fixes over Tailscale, an encrypted link between chosen devices. So far that’s only been tried inside one home.</span></div>
</div>
${has('room.html')?`<div class="duo" id="room" style="margin-top:clamp(2.5rem,6vw,5rem)"><a class="shot roomshot" href="/room" tabindex="-1" aria-hidden="true"><img src="/img/room.webp" width="1280" height="720" loading="lazy" alt=""></a>
<div><h2>See it in a living room</h2><p>We made a 3D room with the projector, the old controllers and two elderly robots who like to play. Turn it around, go up close, or pick up the remote and use the screen on the wall.</p>
<div class="btns"><a class="btn" href="/room">Look around in 3D</a></div></div></div>`:''}</div></section>

<section class="band night" id="games"><div class="wrap"><h2>Five games, no losing</h2>
<p class="lead">They use second-hand Wii controllers that sense how you lean and how your hands move. In one of them, if you miss a move, a goose honks at you.</p>
<div class="games">
<article class="big" id="goose">${show('goose','A Canada goose in a rowing boat lifts its wings while hand and foot shapes come down the river, above the words of Row, Row, Row Your Boat.')}<div><h3>Follow the Goose</h3><p>Like Dance Dance Revolution, but with your arms. Wing shapes float down the river to Row, Row, Row Your Boat, and you lift that arm as each one arrives. The goose copies you, and honks if you miss. Add your feet when you’re ready.</p><p class="uses">1 player. A Wii Remote and a Nunchuk, or two Remotes. The Balance Board is optional.</p></div></article>
<article id="ducks">${show('ducks','An owl in a sun hat surfs a moonlit wave with salmon leaping beside it and ducklings behind.')}<h3>Ducks in a Row</h3><p>Like the balance games in Wii Fit, on a slow wave. You surf by leaning a little to each side. Ducklings you reach follow along behind, and stars you reach fill in the Big Dipper. Salmon leap and orcas swim past.</p><p class="uses">1 player. The Balance Board.</p></article>
<article id="dance">${show('dance','Five owls in coloured hats and boots stand in a row on a wooden deck under string lights.')}<h3>Boots and Feathers</h3><p>Like Just Dance, but you copy a row of owls. It’s a real 32-count line dance. The next step lights up in words. Yellow is your right boot and blue is your left. It’s still waiting for its first human.</p><p class="uses">Anyone in the room. Nothing to hold while you dance.</p></article>
<article id="owls">${show('owls','A ball of red wool rolls down a forest lane toward a group of round owls.')}<h3>Woolly Owls</h3><p>Like bowling in Wii Sports, with a ball of wool and sleeping owls. Aim, swing, and let go of the button. Each owl you touch wakes up, bumps its neighbours and flies to a branch.</p><p class="uses">1 to 6 players. Any Wii Remote works.</p></article>
<article id="kites">${show('kites','Four people fly bright kites with long ribbon tails beside a lake.')}<h3>Long Tails</h3><p>A bit like Snake, but you’re flying a kite. Point your Remote and it goes there. Each bow you catch makes its tail longer. When the sun sets, everyone’s bows are added together.</p><p class="uses">1 to 4 players. A Wii Remote each.</p></article>
<article class="big" id="lean">${show('lean','A blue ball rolls across a plain pale screen to a gold one, which then jumps somewhere else.')}<div><h3>Where it started: Lean</h3><p>This was our first game. You stand on the Balance Board and shift your weight to roll the blue ball into the gold one. It rewards quick, big leans, so the gentler Ducks in a Row took its place on the projector.</p><p class="uses">1 player. The Balance Board. Here, use arrows or a finger.</p><div class="btns"><a class="btn two" href="/try#lean">Play Lean</a></div></div></article>
</div>
${has('media/goose.mp4')?'<p class="fine" style="color:#dbe4ee;margin-top:2rem">The videos come from the games themselves, with a pretend player. The sounds are the games’ own.</p>':''}
<ul class="rules"><li><b>Sit or stand</b>All five are made to be played from a chair too.</li><li><b>Your own range</b>In the newer games, a small lean counts as much as a big one.</li><li><b>No lives, no game over</b>Miss a move and the game carries on.</li></ul>
</div></section>

<section class="band" id="messages"><div class="wrap">
<div class="duo"><div>${ic('note')}<h2>A note on the wall from family</h2>
<p>Family can send a photo, a song or a few words in big letters. One press sends a thumbs up back, with nothing to type. We’ve sent them from a computer so far, and a family phone is next.</p></div>
<figure>${show('message','A message on the projector: a picture of hills, the words The yellow roses are out at last, these are for you, and one big Thumbs up button.','shot')}<figcaption>An example, with a made-up sender.</figcaption></figure></div>
<div class="duo" id="screen"><figure>${has('media/home.mp4')?show('home','The blue choice moves between the big buttons on the home screen, opens a page and comes back.','shot'):show('airplay','The projector’s AirPlay page. 1: Use the same Wi-Fi as the projector. 2: On the iPhone or iPad, swipe down from the top right corner. 3: Tap Screen Mirroring, then Projector.','shot')}<figcaption>${has('media/home.mp4')?'Finding your way around. The choice is always the blue one.':'Putting an iPad on the wall takes three steps, with nothing to install on it.'}</figcaption></figure>
<div>${ic('aim')}<h2>Hard to get stuck</h2>
<p>The button you’re on is always blue. Press OK to open it, or Back to go home. The clock is huge, and the weather is there. When nothing else is playing, the picture frame shows family photos.</p>
<div class="btns"><a class="btn" href="/try">Try it yourself</a></div></div></div>
${has('media/fire.mp4')?`<div class="duo" id="fire"><div>${ic('fire')}<h2>A fire for the evening</h2>
<p>The Fireplace button fills the wall with a crackling fire. There are four, and left and right change them. It goes out by itself if nobody touches the remote for four hours.</p>
<div class="btns"><a class="btn" href="/try#fire">Light one yourself</a></div></div>
<figure>${show('fire','Four fires, one after another: tall flames, glowing embers, a stone hearth and a wide row of flames.','shot')}<figcaption>Our own code draws these four, and the crackle is <a href="https://freesound.org/s/729396/">a real fire</a>. The projector plays filmed fires, which we aren’t allowed to share.</figcaption></figure></div>`:''}
</div></section>

<section class="band sage" id="status"><div class="wrap"><h2>Where it stands</h2>
<div class="duo top" style="margin-top:1.6rem"><div><h3>Working now</h3><ul class="ticks"><li>Four projectors running our system, some of them just for testing</li><li>Photos, clock, weather, YouTube and a very convincing fireplace</li><li>Wii Remotes, Nunchuk and Balance Board</li><li>AirPlay, in short sessions</li></ul></div>
<div><h3>Still to prove</h3><ul class="ticks todo"><li>Looking after it from another city</li><li>Notes sent from a real family phone</li><li>Two of the five games, with a real player</li><li>Whether anyone still uses it in a year</li></ul></div></div>
</div></section>

<section class="band plum"><div class="wrap"><h2>Pull up a chair</h2><div class="doors">
<a href="/guide">${ic('next')}<b>The guide</b><span>What we’ve built, what’s next, the equipment, and what worries us.</span></a>
<a href="/people">${ic('people')}<b>People and projects</b><span>A working list of others doing similar things, and what they’ve published.</span></a>
<a href="/research">${ic('read')}<b>Research notes</b><span>The questions, the limits and the reading behind it all.</span></a>
</div></div></section>`});

const row=(n,tag,cls,t)=>`<li><b>${n}</b><span class="tag ${cls}">${tag}</span><p>${t}</p></li>`;
const hold=(n,name,t)=>`<li><img src="/kit/hold-${n}.webp" width="320" height="320" loading="lazy" alt=""><div><b>${name}</b><p>${t}</p></div></li>`;
const q=(s,t)=>`<details><summary>${s}</summary><div>${t}</div></details>`;
export const guide=()=>page({path:'/guide',title:'The guide: GranDroid OS',desc:'What we’ve built, what we’re building, the equipment, and the hard questions.',body:`
<section class="pagehero wall"><div class="wrap"><div class="say"><h1>The guide</h1><p class="lead">What this is, what works, what doesn’t yet, and what worries us.</p></div><img class="who b-k" src="/art/knitter.svg" width="384" height="514" alt="An old robot in a cardigan and pink slippers waves, holding a mug of tea."><img class="who b-w" src="/art/whittler.svg" width="370" height="496" alt="An old robot with a moustache, a flat cap and red braces holds up a remote."></div></section>
<div class="wrap guide"><nav class="toc" aria-label="On this page"><h2 style="font-size:1.2rem">In this guide</h2><ol><li><a href="#aim">What we’re trying to do</a></li><li><a href="#why">Why these projectors</a></li><li><a href="#inside">What we found inside</a></li><li><a href="#built">What we’ve built</a></li><li><a href="#next">What we’re building next</a></li><li><a href="#kit">The equipment</a></li><li><a href="#control">Ways to control it</a></li><li><a href="#worries">Challenges and worries</a></li><li><a href="#know">How we’ll know</a></li></ol></nav>
<div>
<section id="aim">${ic('aim')}<h2>What we’re trying to do</h2>
<p class="lead">Make technology that a trusted relative adapts to an older person, so the older person doesn’t have to adapt to it.</p>
<p>A relative who likes computers shapes the screen around one person’s habits, tastes and sense of humour, and keeps shaping it.</p>
<p>We chose a projector because it can sit beside the iPad and phone without replacing them. They already do calls, email and the news. The projector is the one we can change ourselves.</p>
<h3>The six goals</h3>
<ul class="rows">
<li><b>Make it work for one person</b><p>Useful every day and hard to get stuck on.</p></li>
<li><b>Look after it from far away</b><p>Fixes and new things arrive without a visit.</p></li>
<li><b>Bring family into the room</b><p>Photos, notes, and the iPad on the wall for everyone to see.</p></li>
<li><b>Make moving around fun</b><p>Games that fit each person’s own range and pace.</p></li>
<li><b>Keep an honest record</b><p>What broke, how long fixes took, and who asked for them.</p></li>
<li><b>Plan a real study</b><p>With a university partner and ethics approval before any study.</p></li></ul>
<div class="note"><p><b>What it isn’t.</b> It isn’t for sale or for medical use, and it isn’t built to watch anyone. We keep it low stakes on purpose, so there’s no banking and no email on it.</p></div>
</section>

<section id="why">${ic('built')}<h2>Why these projectors</h2>
<p class="lead">We don’t think they’re great for movies. For party games in a living room, they’re more than good enough.</p>
<ul class="rows">
<li><b>Cheap and easy to find</b><p>They’re sold new and second-hand, under many names.</p></li>
<li><b>Much the same features</b><p>All five of ours run Android, with Wi-Fi, Bluetooth and a speaker built in. That’s most of what a game console needs.</p></li>
<li><b>Open to change</b><p>We can put our own home screen and games on them.</p></li>
<li><b>A big picture for a group</b><p>Everyone can see it while they’re up and waving their arms. A movie needs a good screen. We make our own games, so we can use big shapes, strong colours and huge words that hold up on an ordinary wall.</p></li></ul>
<h3>The catches</h3>
<ul class="ticks todo">
<li>They aren’t identical inside. The same games run on four of ours, but each one needed its own clean-up. The fifth has a different chip, and we haven’t changed its system yet.</li>
<li>We haven’t measured the delay between moving your arm and seeing it on the wall. Too much would spoil a game.</li>
<li>They came with software we didn’t want. The next part says <a href="#inside">what we found inside</a>.</li></ul>
</section>

<section id="inside">${ic('read')}<h2>What we found inside</h2>
<p class="lead">We bought four of these projectors and used AI tools to look through the software on each one before changing it.</p>
<h3>The basics</h3>
<ul class="ticks">
<li>1 GB of memory, 8 GB of storage, and a real picture of 1280×720.</li>
<li>Android 11. The two where we wrote it down had their last security fixes in February 2022.</li>
<li>They tell apps they’re a Google test device, which they aren’t.</li></ul>
<h3>The parts we didn’t like</h3>
<ul class="rows">
<li><b>Tracking</b><span class="tag no">All four</span><p>A hidden app from the maker starts with the projector. It’s built to report which apps you use and roughly where you are.</p></li>
<li><b>An app store with a lot of power</b><span class="tag no">All four</span><p>The maker’s own store can add and update apps by itself. On a similar projector, <a href="https://github.com/Kavan00/Android-Projector-C2-Malware">another researcher found</a> this store bringing in harmful software. We didn’t see that happen on ours.</p></li>
<li><b>Updates sent in the open</b><span class="tag no">All four</span><p>The updater’s connection isn’t encrypted, so someone in the right place could tamper with what it downloads.</p></li>
<li><b>An open door on the Wi‑Fi</b><span class="tag no">At least three</span><p>A leftover tool from the factory would let anyone on the same Wi-Fi take full control, with no password.</p></li>
<li><b>A known ad program</b><span class="tag no">Two</span><p>It can put ads on top of anything, and it has the same powers as the system itself.</p></li>
<li><b>Analytics in the home screen</b><span class="tag no">At least one</span><p>The home screen had Baidu’s tracking built in.</p></li>
<li><b>A nosy screen-sharing app</b><span class="tag no">One</span><p>It tried every address on the home network, looking for shared files.</p></li></ul>
<p>We watched two of them for a short while and didn’t catch the trackers sending anything. That doesn’t mean they never do.</p>
<h3>What we did about it</h3>
<p>We made each one a clean version of Android from its own software. The tracking, the store, the ad program, the maker’s updater and the open door are gone.</p>
<h3>What we can’t fix</h3>
<p>The core of the system is several years old, and we can’t bring it fully up to date. So we treat these projectors as something that could be broken into one day, and keep banking, passwords and email off them.</p>
<div class="note"><p><b>Have one of these?</b> Look through its apps for <code>com.htc.expandsdk</code> (ads), <code>com.htc.eventuploadservice</code> (tracking), <code>com.htc.storeos</code> (the store) and <code>com.htc.htcotaupdate</code> (the updater). Those are the names on ours, and other models may differ. A factory reset won’t remove them. A guest network helps keep the projector away from your other devices.</p></div>
<div class="btns"><a class="btn" href="https://github.com/slopcouver/grandroid">All our code and findings, on GitHub</a></div>
</section>

<section id="built">${ic('note')}<h2>What we’ve built</h2><p>Most of this was made in about a week in December 2026, using AI coding tools. A person decided what it should do and tried it on a wall.</p>
<ul class="rows">
${row('A cleaned-up projector','Working','ok','These projectors came with advertising software and an app store that reports usage. We backed each one up and put a cleaned version of its own system back. Four now run it.')}
${row('The home screen','Working','ok','Big buttons, a huge clock, the weather and family photos in a wooden frame.')}
${row('Wii controllers','Working','ok','The projector couldn’t talk to them, so we wrote software that does. The Balance Board, Remote and Nunchuk all connect.')}
${row('Five movement games','Partly tried','part','All five run on the projector. A person has played three of them. The line dance is one of the two still waiting.')}
${row('Your iPad on the wall','Short sessions','part','AirPlay works in short sessions. Long ones still need testing.')}
${row('Notes from family','Partly tested','part','Photos, songs and notes arrive when sent from a computer. A family phone is next.')}
${row('Fixes from far away','Not proven','no','The private link works inside one home. We haven’t yet fixed a projector from another city, and that’s the whole point.')}
</ul>
<h3>What changed after trying it</h3>
<div class="scroll"><table><thead><tr><th scope="col">What we noticed</th><th scope="col">What we did</th></tr></thead><tbody>
<tr><td>The surfing threw you from side to side</td><td>Made the steering gentler</td></tr>
<tr><td>A bright signal looked like “go now”, so it was easy to go too soon</td><td>The moving shape now reaches its target on the beat</td></tr>
<tr><td>Colours looked washed out on the wall</td><td>Reset the brightness and colour. We’d blamed the wall</td></tr>
<tr><td>The projector’s own menu couldn’t pair the controllers</td><td>Made a separate page with one instruction</td></tr></tbody></table></div>
</section>

<section id="next">${ic('next')}<h2>What we’re building next</h2><p>These are plans. None of them is finished.</p>
<h3>First</h3><ul class="rows">
${row('Prove it from another city','Next','part','Reach a projector, fix something real, and have nobody visit. Then do it twice more.')}
${row('Time every fix','Next','part','Write down when something was noticed, when it was better, and whether anyone asked first.')}
${row('Notes from a real phone','Next','part','Sent by someone who didn’t build it.')}
${row('Somebody dances','Next','part','Boots and Feathers has five owls and, so far, no humans.')}</ul>
<h3>Then, more say for the person using it</h3><ul class="rows">
${row('Ask first','Proposed','no','A plain question on the screen before anything changes, with “not now” as a real answer.')}
${row('Show what changed, and undo it','Proposed','no','A short list in ordinary words, and a way back.')}
${row('A stop button','Proposed','no','One press that ends the helper’s access, with no need to explain.')}</ul>
<h3>Later</h3><ul class="rows">
${row('Safer on the home network','Researching','no','Limiting what the projector can reach, and what can reach it. We think this matters a lot, and we don’t have the answer yet.')}
${row('A second helper','Idea','no','So that it doesn’t all depend on one person.')}
${row('Odd new controllers','Idea','no','Page-turner pedals, toy guitars and other cheap Bluetooth things with one obvious use.')}</ul>
</section>

<section id="kit">${ic('kit')}<h2>The equipment</h2><p>Cheap, common and mostly second-hand. We like things that sold in huge numbers, are obvious to use, and are now sitting in someone’s cupboard.</p>
<ul class="kit">
<li>${kit('projector','built')}<b>An HY300-type projector</b><p>Small, inexpensive and sold under many names. It runs Android and shows a 1280 by 720 picture. Ours have 1 GB of memory, so everything we make has to be light.</p></li>
<li>${kit('board','kit')}<b>Wii Balance Board</b><p>Senses how you lean, standing or with your feet on it from a chair. Listings run from about $5 to $30.</p></li>
<li>${kit('remote-nunchuk','aim')}<b>Wii Remote and Nunchuk</b><p>One for each hand. They sense tilt and movement. Up to about $40 second-hand.</p></li>
<li>${kit('tablet','tablet')}<b>An iPad or iPhone</b><p>Whatever the person already has. We don’t install anything on it.</p></li>
</ul>
${has('room.html')?`<div class="note"><p><b>Look around in 3D.</b> We’ve modelled the equipment and a living room to put it in. <a href="/room">Open the 3D room</a>.</p></div>`:''}
<h3>The software</h3>
<ul class="ticks"><li><b>Our own:</b> the home screen, notes, Wii connection and games.</li><li><b>Tailscale:</b> the private, encrypted link between chosen devices.</li><li><b>An open-source AirPlay receiver:</b> we use a <a href="https://github.com/jqssun/android-airplay-server">public project</a> with a few small changes.</li><li><b>Environment Canada:</b> the weather.</li><li><b>AI coding tools:</b> they write most of the code. A person decides, checks it on the wall, and answers for it.</li></ul>
<p>Prices are asking prices in Canadian dollars from second-hand listings in December 2026.</p>
</section>

<section id="control">${ic('aim')}<h2>Ways to control it</h2>
<p class="lead">There isn’t one controller. There are several, and each asks something different of the person holding it.</p>
<ul class="hold">
${hold('stock','The remote in the box','Press a button. It runs the whole home screen and some of the games, with nothing to pair.')}
${hold('wii-remote','Wii Remote','Point it, tilt it or swing it. It flies a kite, rolls a ball of wool, or follows one arm.')}
${hold('nunchuk','Nunchuk, or a second Remote','For your other hand. The Nunchuk plugs into the Remote with a cord. A second Remote has no cord, so your arms are freer.')}
${hold('board','Balance Board','Shift your weight, standing or from a chair. It steers the surfing owl, and adds your feet to Follow the Goose.')}
${hold('none','Nothing at all','Put everything down and copy the owls. That’s the line dance.')}
${hold('phone','An iPhone or iPad','Put its screen on the wall with AirPlay. It shows things. It doesn’t steer the games.')}
</ul>
<h3>What works with only the remote in the box</h3>
<div class="scroll"><table><thead><tr><th scope="col">Game</th><th scope="col">Playable?</th><th scope="col">How</th></tr></thead><tbody>
<tr><td>Woolly Owls</td><td><b>Yes</b></td><td>Arrows aim, OK rolls the ball</td></tr>
<tr><td>Long Tails</td><td><b>Yes</b></td><td>Arrows fly one kite</td></tr>
<tr><td>Ducks in a Row</td><td><b>Yes</b></td><td>Left and right move the owl</td></tr>
<tr><td>Boots and Feathers</td><td><b>Yes</b></td><td>Start it, then put the remote down and dance</td></tr>
<tr><td>Follow the Goose</td><td><b>No</b></td><td>It can start and pause, but the game needs your arms</td></tr></tbody></table></div>
<p>That’s how the games are built. We haven’t yet had someone play each one this way on the wall.</p>
<h3>How many at once?</h3>
<p>Bluetooth allows up to <a href="https://en.wikipedia.org/wiki/Piconet">seven active devices</a> at once. A Nunchuk doesn’t count, because it plugs into a Remote. The most Remotes we’ve noted on one projector so far is two. Long Tails is made for four, and we still have to try that.</p>
<div class="note"><p><b>A rule we’re considering.</b> The remote in the box should always work, and everything else should be optional. It’s familiar and it’s always there. If a Wii Remote is flat, lost or too much bother that day, there should still be something to play.</p></div>
<p>We’d also like to know which one a person picks up without being asked. Several things on a coffee table that all look like remotes could be a problem of its own.</p>
</section>

<section id="worries">${ic('worry')}<h2>Challenges and worries</h2><p>These are the questions we’d ask if someone else had built it.</p><div style="margin-top:1.6rem">
${q('Who’s really in charge?',`<p>This is the hardest one. One relative chose it, built it and holds the keys. <a href="/research#r7">Research on smart homes</a> shows how easily control moves to whoever installs a device, even when they mean well.</p><p>Being quick is good for the helper. It could also mean changing things before the person has had a say. That’s why asking first, undo and stop are on our list.</p>`)}
${q('Can the helper see what’s going on?',`<p>Nothing we’ve built is meant to watch or listen. But the link gives a helper a lot of access, including to the photos and notes on the projector. The home screen always shows whether the link is on.</p><p>The games keep a few recent readings from the controllers so we can fix them. They don’t record names.</p>`)}
${q('Is a cheap projector safe on home Wi-Fi?',`<p>It’s a fair worry. In 2025 the <a href="https://www.ic3.gov/PSA/2025/PSA250605">FBI warned</a> that some off-brand Android devices, projectors included, arrive with hidden malicious software or pick it up during setup.</p><p>We found <a href="#inside">some of that on ours</a>, and replaced the software with a cleaned-up version. We expect that helps, but we haven’t measured it, and some risk is still there. Putting it on a guest network is a sensible step where the home allows it. Limiting what it can reach is on our list to research.</p>`)}
${q('What if the helper gets busy, or loses interest?',`<p>Then we have a problem. Right now one person understands the whole thing. We want a second helper, plain notes, and a way to hand the projector over so that it still works without us.</p>`)}
${q('Does doing it for someone make them more dependent?',`<p>It might. A <a href="/research#r21">UK government report</a> separates doing something with a person from doing it for them. Doing it for them is quicker, and may deepen dependence.</p><p>We’re trying to take on the tedious upkeep and leave the choices alone. We don’t always know which is which.</p>`)}
${q('What about people who don’t have a relative like that?',`<p>Many don’t. In a <a href="/research#r4">Swedish survey</a> of people aged 65 to 85 who use digital devices, 11% had nobody to ask. Could a seniors’ centre or a library play that part? We’d love to find out.</p>`)}
${q('Isn’t this what an iPad is for?',`<p>For most things, yes. The iPad does calls, email and the news, and it stays. The projector does what an iPad can’t: a big picture for the whole room, and something to wave your arms at.</p>`)}
${q('Can someone trip on the board?',`<p>Any board on the floor can trip someone, so it should be put away after playing. Our five current games are all made to be played from a chair too. They’re games, and we make no health claims for them.</p>`)}
${q('Is it a bit patronizing?',`<p>We worry about that too. Big buttons and clear words suit most people, but cartoon owls might not. If the person using it finds something silly or ugly, it should go. That includes the robots.</p>`)}
${q('Can I have one?',`<p>Not yet. It’s a prototype, not a product, but <a href="https://github.com/slopcouver/grandroid">all our code and findings are public</a>, so you could build your own. If you’re doing something similar, the <a href="/people">people and projects</a> list is a good place to start.</p>`)}
</div></section>

<section id="know" style="padding-bottom:0">${ic('people')}<h2>How we’ll know it’s working</h2><p>We haven’t met any of these yet.</p><ul class="ticks todo">
<li>It gets switched on without anyone being asked to, and it’s still in use after a month, then a year.</li><li>Three real fixes from another city, with nobody visiting, and a note of how long each one took.</li><li>Photos or notes sent most weeks, and answered.</li><li>Someone asks to play.</li><li>A log entry every week, including the embarrassing ones.</li></ul>
<div class="btns"><a class="btn" href="/people">See who else is doing this</a><a class="btn two" href="/research">Read the research notes</a></div></section>
</div></div>`});

const readLabel={full:'we’ve read it in full',part:'we’ve read part of it',abstract:'we’ve read the summary',none:'on our reading list'};
const intro={makers:'Relatives who built something for one older person. This is where we feel most at home.',research:'People whose work helps us ask better questions, grouped roughly from west to east.',systems:'Whole systems, and people taking the same kind of hardware apart.',wii:'Other people giving old Wii controllers a second life.',products:'Things you can buy. We look for good ideas, and for things we’d rather not copy. Their health claims are theirs.',groups:'Canadian organizations that work on aging and technology.'};
const entry=x=>`<li data-k="${x.k}"><h3>${x.u?`<a href="${x.u}">${x.n}</a>`:x.n}</h3><p class="where">${x.w}${x.p?`. ${x.p}`:''}</p><p>${x.a}</p><p><b>Why we follow it:</b> ${x.f}</p>${x.pubs?`<ul class="pubs">${x.pubs.map(([t,y,u,r])=>`<li><a href="${u}">${t}</a> (${y}) <span>${readLabel[r]}</span></li>`).join('')}</ul>`:''}${x.seen==='paper'?'<p class="where">Workplace taken from their papers. We haven’t confirmed it on their own page.</p>':''}</li>`;
export const people=()=>page({path:'/people',title:'People and projects: GranDroid OS',desc:'A working list of people doing similar projects: where they are, what they’ve made and what they’ve published.',body:`
<section class="pagehero wall"><div class="wrap"><div class="say"><h1>People and projects</h1><p class="lead">Our working list of people doing similar things: who they are, where they are and what to read.</p></div><img class="who b-k" src="/art/knitter.svg" width="384" height="514" alt="An old robot in a cardigan and pink slippers waves, holding a mug of tea."><img class="who b-w" src="/art/whittler.svg" width="370" height="496" alt="An old robot with a moustache, a flat cap and red braces holds up a remote."></div></section>
<div class="wrap" style="padding-block:2.5rem 5rem">
<div class="tools"><label for="find">Find a person, place or topic</label><input id="find" type="search" autocomplete="off" placeholder="Try grandparents, Finland or remote">
<div class="chips" role="group" aria-label="Show"><button type="button" data-k="all" aria-pressed="true">Everything</button>${Object.entries(kinds).map(([k,t])=>`<button type="button" data-k="${k}" aria-pressed="false">${t}</button>`).join('')}</div>
<p class="count" id="count" role="status"></p></div>
<div class="note"><p>Last checked ${checked}. Everything here comes from public websites and published papers. Being on the list doesn’t mean someone knows about this project or agrees with it.</p></div>
${Object.entries(kinds).map(([k,t])=>`<section class="group" id="${k}"><h2>${t}</h2><p>${intro[k]}</p><ul class="who-list">${list.filter(x=>x.k===k).map(entry).join('\n')}</ul></section>`).join('\n')}
<section style="padding-top:3.5rem"><h2>What we haven’t found yet</h2><p>We haven’t found a project that puts a home screen, movement games and care by a relative together on one projector. We may have missed one. This list comes from a few days of searching, some of it with AI tools, and not from a full review.</p><p>We’ve also mostly found relatives talking. The older person’s own voice is hard to find, here as well.</p></section>
</div>`});

const g=(d,w=2)=>`<svg viewBox="0 0 24 24" aria-hidden="true"><path fill="none" stroke="currentColor" stroke-width="${w}" d="${d}"/></svg>`;
const key=(k,label,inner)=>`<button type="button" class="k-${k}" data-k="${k}" aria-label="${label}">${inner}</button>`;
// The remote is our own drawing of the one that comes with the projector.
const remote=`<div class="rem"><div class="keys" role="group" aria-label="Remote">${key('power','Power',g('M12 3v9M7.500 6.200a7.500 7.500 0 1 0 9 0',2.4))}${key('source','Source: HDMI',g('M4 4h11v9H4ZM9 13v6h11V10h-5M7 8.500h5M12 14.500h5',1.8))}${key('airplay','AirPlay',g('M7 17H4V5h16v12h-3',1.8).replace('</svg>','<path fill="currentColor" d="m12 13 5 7H7Z"/></svg>'))}${key('mouse','Mouse pointer','<svg viewBox="0 0 24 24" aria-hidden="true"><path fill="currentColor" d="M7 10V8a5 5 0 0 1 4.300-4.900V10ZM12.700 3.100A5 5 0 0 1 17 8v2h-4.300ZM7 11.500h10V16a5 5 0 0 1-10 0Z"/></svg>')}${key('mute','Mute',g('M4 9.500h3l5-4v13l-5-4H4ZM15.500 9.500l5 5M20.500 9.500l-5 5',1.8))}<div class="pad">${key('up','Up',g('m6 15 6-6 6 6',2.6))}${key('left','Left',g('m15 6-6 6 6 6',2.6))}${key('right','Right',g('m9 6 6 6-6 6',2.6))}${key('down','Down',g('m6 9 6 6 6-6',2.6))}${key('ok','OK','OK')}</div>${key('back','Back',g('M9 5 5 9l4 4M5 9h9a4.500 4.500 0 0 1 0 9H7'))}${key('menu','Menu: More',g('M5 7h14M5 12h14M5 17h14'))}${key('home','Home',g('m3 12 9-8 9 8M6 10v10h4v-6h4v6h4V10'))}${key('quieter','Volume down',g('M5 12h14',2.8))}${key('louder','Volume up',g('M5 12h14M12 5v14',2.8))}</div></div>`;
export const roomPage=()=>page({full:1,path:'/room',title:'The room in 3D: GranDroid OS',desc:'Look around a living room with the projector, the old controllers and two elderly robots, and use the screen on the wall.',body:`
<link rel="stylesheet" href="/try.css">
<h1 class="sr">The room in 3D</h1>
<div class="room" id="room"><div class="stage" id="stage"><img class="poster" src="/img/room.webp" width="1280" height="720" alt="A living room with a picture projected on the wall. One robot sits in an armchair and another stands on the board.">
<div class="wait" id="wait"><p>Moving the furniture in…</p><progress max="1" value="0" aria-label="Loading the room"></progress></div>
<p class="hint" id="hint" hidden>Drag to turn. The screen on the wall works: tap it, or press Remote.</p>
<div class="ctl" hidden><label><span>Go to</span><select id="views">${[['room','Whole room'],['projector','Projector'],['board','Board'],['chair','Armchair'],['wall','Wall']].map(([v,t])=>`<option value="${v}">${t}</option>`).join('')}</select></label>
<button type="button" id="hold" aria-expanded="false" aria-controls="deck">Remote</button></div>
<div class="zoom" role="group" aria-label="Zoom and reset" hidden><button type="button" id="in" aria-label="Move closer">+</button><button type="button" id="out" aria-label="Move back">−</button><button type="button" id="reset" aria-label="Reset the view">Reset</button></div></div>
<div class="deck" id="deck" hidden><p class="say2" id="cap" aria-hidden="true"></p><p id="more" hidden></p><p class="sr" id="live" role="status"></p>${remote}</div></div>
<div hidden><div class="tv" id="tv" role="group" aria-label="The projector’s screen, on the wall"></div></div>
<dialog id="info" aria-label="About this room"><button type="button" class="shut">Close</button><h2>About this room</h2><p>This is our equipment in a living room, drawn to scale. Some of the sizes are our best guess. We made it so we can show how things are set up without filming anyone’s home. They’re our own drawings of real products, with no logos.</p><p>With a keyboard, use the arrow keys to turn the room, + or − to zoom and 0 to reset. A wall disappears while you look from behind it.</p><p>The screen on the wall is the same pretend one as on <a href="/try">Try it</a>, with sound. It runs by itself, and the robots play along. Press Pause autoplay to stop everything, or take over: tap the screen, press Remote, or tap the little remote on the side table. While the remote is out, the arrow keys, Enter and Escape work it instead of turning the room.</p><div class="strip">${['line-up','projector','playing','board'].filter(n=>has(`kit/scene-${n}.webp`)).map(n=>`<img src="/kit/scene-${n}.webp" width="1280" height="720" loading="lazy" alt="${{'line-up':'The equipment side by side: projector, small remote, Wii Remote, Nunchuk, Balance Board, tablet and phone.',projector:'The projector on a side table, throwing its picture on the wall.',playing:'A robot in an armchair plays with a remote.',board:'A robot stands on the board in front of a game on the wall.'}[n]}">`).join('')}</div><div class="btns"><a class="btn" href="/guide#kit">Read about the equipment</a></div><div class="legal">${small}</div></dialog>
<script>{const d=document.getElementById('info');document.addEventListener('click',e=>{if(e.target.id==='aboutroom')d.showModal();else if(e.target===d||e.target.className==='shut')d.close()})}</script>
<script src="/fire.js" defer></script><script src="/try.js" defer></script><script type="module" src="/room.js"></script>`});

export const tryPage=()=>page({path:'/try',title:'Try it: GranDroid OS',desc:'A pretend version of the projector’s screen that you can use in your browser.',body:`
<link rel="stylesheet" href="/try.css"><script>document.documentElement.classList.add('fit')</script>
<section class="wall"><div class="wrap trywrap">
<h1>Try it</h1><p class="lead">This is a pretend version of the projector’s screen. Use the remote, tap the screen, or click it and press the arrow keys.</p>
<div class="desk"><div class="tv" id="tv" tabindex="0" role="group" aria-label="Pretend projector screen. Arrow keys move, Enter opens, Escape goes back."><img src="/img/home.webp" width="1280" height="720" alt="The projector’s home screen." style="width:100%"></div>
<div class="under"><div class="words" aria-hidden="true"><p class="say2" id="cap"></p><p id="more"></p></div><p class="sr" id="live" role="status"></p><button type="button" class="mini" data-open="notebox">Send a note</button><button type="button" class="mini" data-open="about" aria-label="About this copy">?</button></div>
${remote}</div>
<noscript><p>The pretend screen needs JavaScript. The <a href="/#games">home page</a> has pictures and videos of the same things.</p></noscript>
</div></section>
<dialog id="sheet"><button type="button" class="mini" data-close>Close</button><div></div></dialog>
<section class="band" id="notebox"><div class="wrap duo top"><div>${ic('note')}<h2>Send it a note</h2><p>On the real one, family send notes from a phone or computer. Here you can play both parts. Your note stays on this page and isn’t sent to anyone.</p></div>
<form class="send" id="send"><label>From<input name="from" maxlength="16" autocomplete="off" placeholder="You"></label><label>Your note<textarea name="text" rows="3" maxlength="110" placeholder="The kettle’s on. Come over any time."></textarea></label><button class="btn" type="submit">Send it to the screen</button></form></div></section>
<section class="band sage" id="about"><div class="wrap"><h2>What’s different on the wall</h2><ul class="ticks"><li>The real one is as wide as your wall allows, and you sit across the room from it.</li><li>Five of the games here are recordings, and the real ones follow your arms and feet. Lean is one you can play.</li><li>The fires here are drawn by our own code. The projector plays filmed ones, which we aren’t allowed to share. The crackle is <a href="https://freesound.org/s/729396/">a real fire</a>, recorded by HECKFRICKER.</li><li>We built this copy for the website. It looks and moves like the real screen, but it’s simpler.</li><li>We drew the remote from a photo. We haven’t checked what its source and mouse buttons do on ours.</li></ul><div class="btns"><a class="btn" href="/guide">Read the guide</a><a class="btn two" href="/#games">Watch the games</a><a class="btn two" href="/room">See it in a 3D room</a></div></div></section>
<script src="/fire.js" defer></script><script src="/try.js" defer></script>`});
