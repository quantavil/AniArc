# Privacy Policy

AniArc is a client-side app for MyAnimeList, AniList, and public supplemental anime metadata. It does not operate a backend, require an AniArc account, or include analytics, advertising, or crash-reporting SDKs.

## Data stored on your device

- **Library and metadata:** Room database (`aniarc.db`) stores your tracked entries, cached media details, enrichment data, and optional search history.
- **Preferences:** DataStore stores appearance, feed, notification, and last-active-tab preferences.
- **Credentials:** MyAnimeList and AniList OAuth tokens are stored in encrypted DataStore using Google Tink AEAD with a master key backed by Android Keystore. Tokens are not included in JSON backups or Android cloud backup.
- **Airing alerts:** A local SharedPreferences file tracks which airing notifications were already shown.

Android cloud backup and device transfer explicitly exclude the Room database, preferences, token keyset, encrypted token store, and airing alert state. Use the app's JSON export/import feature to move data between devices manually.

## Network endpoints

AniArc contacts only the following services, and only to provide app features you invoke:

- `myanimelist.net` — OAuth login, MyAnimeList API v2, and MAL News RSS/HTML
- `anilist.co` — optional OAuth login, list sync, and metadata enrichment
- `api.tenrai.org` / `api.jikan.moe` — supplemental metadata (reviews, characters, genres, statistics)
- `api.github.com` / `github.com` — optional release update checks and browser handoff
- `raw.githubusercontent.com` — MyDubList dub-availability index

No request contains an AniArc identifier, analytics tag, or tracking cookie. Signing out clears stored tokens and provider-specific local library data; you can also clear the image cache or uninstall the app to remove all local data.

## Permissions

- `INTERNET`, `ACCESS_NETWORK_STATE` — API and image requests
- `POST_NOTIFICATIONS` — optional airing notifications (requested only when you enable the setting)

## Contact

Questions or privacy requests can be opened at <https://github.com/quantavil/AniArc/issues>.
