# NetSky

the living room, rewired.

A Fire TV and Android TV app for the servers you already run. Three moods, one remote.

**On demand** is the shelf: films, series, and the libraries Jellyfin already knows about.
**Live** is the guide: TVHeadend channels, what's on, and the logos those servers are willing to hand over.
**Retro** is the surf: teletext pages, a zap button, and channels NetSky builds out of your own libraries.

No account with us. No posters of ours. The television asks your house.

## Download

The installable build is published by the workflow, not stored in git.

[**netsky.apk**](https://github.com/damianraine/netsky/releases/download/continuous/netsky.apk)

That address stays the same. Every push to `main` rebuilds it and replaces the file on the `continuous` release. A tag such as `v1.2.0` publishes a numbered release as well.

The first time the build is still running, that link answers 404. Give the workflow a minute.

Sideload onto a television that already trusts the computer:

```
adb connect <fire-tv>
adb install -r netsky.apk
```

The APK is signed with the public CI debug key so it can be installed without a private keystore. It is not an Amazon Appstore signature. Updating later means installing the next file over the top.

## What it will and will not fetch

Posters, backdrops, and title logos come from **your Jellyfin**. Channel icons and programme stills come from **TVHeadend**, then from a free XMLTV file you supply, then from a free logo folder you host. If none of those answer, you get the title and nothing else.

NetSky does not call a poster catalogue, and it does not ship broadcaster logos. The full rules are in [docs/pictures.md](docs/pictures.md).

On first boot it listens for Jellyfin (the official "who is JellyfinServer?" hello) and knocks on the local /24 for TVHeadend and Jellyfin. You can also type an address. Passwords stay in the Android keystore on the television. They are not written into logs.

If you would rather walk the rooms before connecting anything, choose the preview. The titles in there are fiction. The cards are type, not downloaded art.

## The knobs

Settings can hide a library, sort the guide by number or by name, prefer a direct file or a compatible stream, point at a logo folder, and point at an XMLTV file. Retro will group a library, a genre, a decade, a series marathon, the short ones, the long ones, and one shuffled surprise. Page 100 is the index. Three digits and you have changed channel.

From 15 October the house goes spooky, and Bonfire Night burns through 5 November. Christmas starts the next morning and stays up through Twelfth Night, 6 January. Those shelves only hold the matching shows and films, and a title you finish this year steps off the shelf until next year. Christmas, Halloween, and Bonfire Night stay in the side menu all year, and opening one still lists what you already watched. Movies and TV each have their own genres there. Next Up uses the series poster and both titles. Left and right on the remote whoosh: the first press skips ten seconds, and another press before the moment passes jumps further. The same whoosh steps through live channels and retro pages. A title can be saved on the device for later, and Jellyfin is told where you left off. TVHeadend is signed in with the digest password it usually asks for.

## Licence

Code is [Apache-2.0](LICENSE). Third-party logo packs stay under their own licences. The [picons](https://github.com/picons/picons) collection is GPL-3 and is not included. Point NetSky at a copy you are allowed to use.

Not affiliated with Netflix, Sky, Amazon, Jellyfin, or TVHeadend. Those names belong to their owners. NetSky just sits in the living room and talks to the servers you typed in.
