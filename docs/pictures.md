# Where the pictures come from

NetSky does not ship posters, programme stills, or channel logos. A public app has no business redistributing somebody else's artwork. The television asks the servers you already run.

## Posters, backdrops, and title logos

On Demand art is loaded from **your Jellyfin server**, and only from there.

| On screen | Jellyfin image |
| --- | --- |
| Poster | `Items/{id}/Images/Primary` |
| Next Up and Continue Watching | The series `Primary`, never the episode still. The episode name sits underneath. |
| An episode inside a series | `Thumb`, then `Primary`, then the series poster |
| Hero background | For an episode, the series backdrop. Otherwise `Backdrop`, then the series backdrop. |
| Clearlogo | `Logo` |

The request uses your access token in a header. The token is not put in the URL. If Jellyfin has no image, NetSky shows the title and nothing else. It does not call The Movie Database, fanart.tv, or any other catalogue.

## Guide and channel icons

Live TV tries sources in this order:

1. **TVHeadend.** The channel's `icon_public_url` (or an `imagecache/` path). Programme stills come from the EPG event when TVHeadend has one. Paths that point at the server's own disk (`/usr/share/...`, `file://...`) are ignored.
2. **A free guide file you supply.** An XMLTV URL can fill a missing logo or a channel that has no programmes. Listings and icons are taken from that file.
3. **A free logo directory you host.** Set the logo-pack address in settings. NetSky asks for `{pack}/{utf8-name}.png` and `{pack}/{snp-name}.png`, using the same service-name rules as picon packs. The [picons](https://github.com/picons/picons) project is GPL-3. NetSky does not bundle it. Point the setting at a copy you are allowed to use.

If none of those answer, the channel is shown by name. No substitute broadcaster logo is invented.

## Preview mode

With no server connected, the shelves use original sample titles so you can walk the interface. Those cards are type, not downloaded posters.
