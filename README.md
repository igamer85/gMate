# gMate

gMate is a fabric client mod for minecraft that replace the normal boring lobby menu with a custom squad style lobby UI. i started building this mostly for my own server and friends because normal minecraft menus feel pretty outdated when you are playing smp or minigames with a squad.

> **Disclaimer:** **i am not a professional coder, and i have used a good amount of AI (Google Gemini) in my projects to help write and fix the code.** this is just a personal hobby project shared openly under the MIT license "as is" with no guarantees, so **use it at your own risk.**
>
> this is an unofficial minecraft community mod. not approved by or associated with Mojang or Microsoft.

## what this mod actually does

- **custom squad lobby UI:** gives a 4 player squad style lobby screen with sharp 4k scaled UI textures so it dont look blurry on bigger screens.
- **vanilla menu toggle:** if you ever want the normal default minecraft menu back, you can just toggle `useVanillaMenu` without losing your other features. your choice also save to your account so even if you reinstall the mod it remembers it.
- **real per-smp stats and balance:** shows your actual stats and economy balance separately for each smp server instead of fake placeholder numbers.
- **account login with session lock:** checks proper hashed passwords and allows only one active session per username at a time so nobody else can mess with your login.
- **social and quick controls:** friend list, squad lobby controls, server selector and voice controls built right inside the UI.

## how it works

basically the mod hooks into the fabric client screens and renders its own custom lobby overlay using the upscaled assets. when you log in, it talks to the gMate backend and the server-side `gMate-Bridge` plugin to pull your real stats, economy balance, and saved settings (like your vanilla menu preference).

if a server has `gMate-Bridge` installed, your stats update per server automatically. if you dont want the custom menu, flipping the vanilla menu toggle tells the mod to skip the custom screen while keeping account sync running in the background.

## installation

1. install Fabric loader for your minecraft version and put Fabric API in your `mods` folder.
2. download the latest `.jar` from the **Releases** section of this repo.
3. drop the jar into `.minecraft/mods` and launch the game.

check the **Wiki** tab for more details on how everything connects together.

## license

released under the MIT License, check [LICENSE](LICENSE) file.

## upcoming features (planned)

these are some things we are planning to add next:
- **minigames hub integration:** squad ready-up and matchmaking UI right inside the lobby for 1v1, 2v2, 4v4 and hide and seek modes.
- **better bedrock + companion sync:** smoother crossplay support with the companion app once voice linking and live controls are fixed properly.
- **more lobby polish:** cleaner party invites and server switching without needing to disconnect back to title screen.
