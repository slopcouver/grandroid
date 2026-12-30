# The weather drawings

`weather-icons.html` draws all eight in a row: sun, part, cloud, rain, storm, snow, fog, moon.
Take a picture of it with a clear background, 1216 x 132, and cut it into eight pieces of 152 x 132:

    "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome" --headless --hide-scrollbars \
      --default-background-color=00000000 --window-size=1216,132 --screenshot=icons.png weather-icons.html

They are used at two sizes: on the weather button and on the week's page.
