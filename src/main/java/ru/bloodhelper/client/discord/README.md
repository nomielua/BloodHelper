# BloodHelper Discord Rich Presence

Uses the BloodHelper application (1560978569197396022), with the BloodHelper logo as
its large image. Players do not need a developer application, token, key or OAuth login.
The logo URL is public artwork already used by the BloodHelper project on Modrinth.

Enable Discord Rich Presence, open desktop Discord and join a world.
The first native row describes the server (Playing on / Играет на), singleplayer,
or your custom text. Empty custom text uses a neutral Minecraft description without
revealing the server. The second row contains the optional nickname, loaded mod
version and optional currently playing song. The image tooltip shows BloodHelper,
its loaded version and Fabric. Both rows have conservative UTF-8 limits.

Session time starts when joining a world and does not reset on a song change,
Discord reconnect, or ordinary tick. It resets when joining another world, and
can be disabled with Session time / Время игры. No save/world name is sent.
The module and music sharing still start OFF. Existing enabled, nickname, text
and music preferences are preserved. Saving text does not enable the module.
Streamer Mode, disconnect and disabling the module clear the activity.

Only local IPC is used. Windows uses Minecraft's existing JNA; Linux/macOS use
Unix sockets. No Discord user credentials are read or collected. Rate limits,
acknowledgements, retries and shutdown cleanup are unchanged.

The optional tools/DiscordPresenceSmokeCheck.java checks the real Windows IPC
handshake, BloodHelper identity, two text rows, artwork and timestamp acknowledgement,
and clears the generic test activity in finally. Successful acknowledgement proves
RPC acceptance, not the visual appearance of every Discord client layout.

Maintainer portal description:
BloodHelper — мод для Minecraft с настраиваемым HUD, плавным зумом, музыкальным
плеером и удобными инструментами для игры на Bloodstone.

References:
- https://docs.discord.com/developers/topics/rpc
- https://docs.discord.com/developers/discord-social-sdk/development-guides/setting-rich-presence
