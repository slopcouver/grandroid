# GranDroid demo videos

Short videos of our own games and screens. They are made on a computer from the real game code, with a pretend player. They were **not** filmed on a wall, and nobody is playing.

| Video | What it shows |
|---|---|
| `goose` | Follow the Goose: wings follow the arms in time with the song. One move is missed, so the goose honks and shows it again. |
| `ducks` | Ducks in a Row: riding the wave past orcas, leaning to pick up ducklings and stars. |
| `dance` | Boots and Feathers: 16 counts of the dance at Medium speed. |
| `owls` | Woolly Owls: aim, swing, the wool rolls, the owls wake up. |
| `kites` | Long Tails: four kites collecting bows. |
| `lean` | Lean, our first game: standing on the board, leaning to roll the blue ball into the gold one. |
| `fire` | Four fires, one after another. Our own code draws them (`site/src/fire.js`). The projector plays filmed fires, whose licence is for use at home only, so they are not shown or kept here. |
| `home` | The home screen: the blue choice moves between the buttons, opens the AirPlay page and comes back. |
| `message` | "1 new" shows on the home screen, the note is opened, and one press sends a thumbs up. The sender, the words and the picture are made up. |
| `all` | The best parts of each, one after another. |

- `full/`: 1280x720. The games, Lean and the fires each have a second file with sound, such as `goose-sound.mp4`.
- `web/`: 960x540 for a web page (`.webm` and `.mp4`), and a still picture (`.webp`) to show before it plays. The same ones have sound here.
- `src/`: the code that makes them.

## The sound

Each game's own notes and music, worked out by the game's own code and in step with the pictures. The videos are only made equally loud. Lean had no sound until 30 December 2026, when it got the same plucked notes as the other games. The crackle is a real fire: [Campfire 02 by HECKFRICKER](https://freesound.org/s/729396/), CC0, made more even and joined into a loop. `home`, `message` and `all` are silent.

## Make them again

    demos/make.sh            all of them
    demos/make.sh goose      just one
    demos/make.sh sound      only the games' sound again, on the pictures already made

It needs Android Studio with the Android 36 SDK, Google Chrome, node, ffmpeg, cwebp, and playwright-core in the `node_modules` of a project next to this one. It uses no projector and no internet.

## What is different from the wall

- The room, the wall and the projector's own light and blur are missing.
- The player is made up by the code, and does better than most people would.
- Changes from one screen to another are plain cuts.
- The small "B" in Ducks in a Row is really there: it marks which feel of the board is being tried.
