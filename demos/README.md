# GranDroid demo videos

Short videos of our own games and screens. They are made on a computer from the real game code, with a pretend player. They were **not** filmed on a wall, and nobody is playing.

| Video | What it shows |
|---|---|
| `goose` | Follow the Goose: wings follow the arms in time with the song. One move is missed, so the goose honks and shows it again. |
| `ducks` | Ducks in a Row: riding the wave past orcas, leaning to pick up ducklings and stars. |
| `dance` | Boots and Feathers: 16 counts of the dance at Medium speed. |
| `owls` | Woolly Owls: aim, swing, the wool rolls, the owls wake up. |
| `kites` | Long Tails: four kites collecting bows. |
| `home` | The home screen: the blue choice moves between the buttons, opens the AirPlay page and comes back. |
| `message` | "1 new" shows on the home screen, the note is opened, and one press sends a thumbs up. The sender, the words and the picture are made up. |
| `all` | The best parts of each, one after another. |

- `full/`: 1280x720. `goose-sound.mp4` and `dance-sound.mp4` have the game's own music. The others are silent.
- `web/`: 960x540 for a web page (`.webm` and `.mp4`, no sound), and a still picture (`.webp`) to show before it plays.
- `src/`: the code that makes them.

## Make them again

    demos/make.sh            all of them
    demos/make.sh goose      just one

It needs Android Studio with the Android 36 SDK, Google Chrome, node, ffmpeg, cwebp, and playwright-core in the `node_modules` of a project next to this one. It uses no projector and no internet.

## What is different from the wall

- The room, the wall and the projector's own light and blur are missing.
- The player is made up by the code, and does better than most people would.
- Changes from one screen to another are plain cuts.
- The small "B" in Ducks in a Row is really there: it marks which feel of the board is being tried.
