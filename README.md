# Odd Piglins

**Beta.** New piglins for Minecraft servers, regular and zombified, plus a brute, four hoglins and a zoglin. They work for
Java and Bedrock players on the same server.

| | | |
|---|---|---|
| ![The Piglins](cards/piglins.png) | ![The Zombified](cards/zombified.png) | ![The Brute](cards/brute.png) |
| ![The Hoglins](cards/hoglins.png) | ![The Zoglin](cards/zoglin.png) | |

## Who's who

They fight, trade and turn like the ones you know. They just look meaner doing it.

- **The Piglins:** Vest, One Shoulder, Big Belly and Gold Tusk. Vest has a golden sword, the others use their fists. Give one gold and
  he holds it up for a good look before he trades.
- **The Zombified:** the same four, later. Each piglin turns into his own zombie, so Vest stays Vest.
- **The Brute:** big, scarred, and carries a golden axe. He has a zombified half too.
- **The Hoglins:** built like warthogs, in brown, red, grey and black.
- **The Zoglin:** what's left of one.

Good to know:

- **They only appear when an operator types a command.** Nothing changes in your world until then.
- They don't turn into zombies by themselves outside the Nether. `/piglins turn` does it.

## Installing

Made for Paper 26.3 and Geyser 2.12.2. Download these from the
[releases page](https://github.com/nufegiyq/odd-piglins/releases) and put them in your server folder:

| File | Goes in |
|---|---|
| `OddPiglins.jar` | `plugins/` |
| `OddPiglinsBedrock.jar` | `plugins/Geyser-Spigot/extensions/` |
| `oddpiglins.mcpack` | `plugins/Geyser-Spigot/packs/` |

Restart the server. Java players are offered the look when they join, straight from the release. Anyone who says
no sees the game's own piglins and hoglins. If you don't have Bedrock players, you only need `OddPiglins.jar`.

You don't need to download `oddpiglins-java.zip`. That's the file Java players get by themselves.

## Commands

For operators:

| Command | What it does |
|---|---|
| `/piglins` | Brings one, picked at random |
| `/piglins come vest` | Brings that one: `vest`, `shoulder`, `belly`, `goldtusk` or `brute`, each also with `_zombie`; `hoglin_brown`, `hoglin_red`, `hoglin_grey`, `hoglin_black` or `zoglin` |
| `/piglins crowd 10` | Brings that many, up to 30. You can add `piglin`, `zombie`, `hoglin` or a player's name |
| `/piglins show` | Lines up all fifteen, standing still, just to look at |
| `/piglins stay`, `/piglins walk` | Makes them stand still, or lets them go |
| `/piglins turn` | Turns them into their zombified selves (not in the Nether) |
| `/piglins mad` | Sends the zombified piglins after you |
| `/piglins remove` | Removes them all |
| `/piglins pack` | Reads the settings again and checks the Java download address |

There can be 40 at once.

## What's been tested, and what hasn't

This is version 0.1.2, a beta. Try it on a test server first, and keep backups.

- **Tested with pretend players:** arriving, chasing, being beaten, taking gold, and turning into zombies; and that
  nothing is left behind. Thirty at once took about 7 of the 50 milliseconds a server has for each tick.
- **Seen in the game** on a small test server. The version before this one, with the same pictures and moves.
- **Not tested on a real Bedrock device:** any of them, as far as we know.
- **Not tested:** the brute in the tight spots of a real bastion. He looks wider than the space he takes up, so he may poke
  through walls.

Something odd? Please open an issue.

## Building them yourself

Needs Python 3, Java 25, and a Paper server that has been started once with Geyser installed.

    bash build.sh /path/to/your/paper-server

| Folder or file | What it is |
|---|---|
| `plug/` | The Paper plugin: what they carry and turn into, and the moving pieces Java players see |
| `ext/` | A small Geyser extension, so Bedrock players see the piglins' own bodies |
| `models/` | The bodies: every box and the paint |
| `motion.py` | How they move, written once for both Java and Bedrock |
| `export.py`, `bedrock.py` | Turn the models into the Java and Bedrock packs |

If you change how they look, your `oddpiglins-java.zip` will be different, so host your own and set `java-pack-url`.

## Lookalikes

If you think one of them looks like someone's work, please open an issue here. I'll credit the artist and
reach out to ask their permission.

## Credits

Designed by nufegiyq, built with Claude Code.

## License

Free to use, change and share under the [MIT License](LICENSE), artwork included. Not affiliated with Mojang,
Microsoft, PaperMC or GeyserMC, whose work they run on.
