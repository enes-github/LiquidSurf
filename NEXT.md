# liquidsurf-next

Local working copy of LiquidSurf (copied from `C:/Users/Enes/AndroidStudioProjects/LiquidSurf` at 1.6.0, commit 0b4927f).
Not connected to GitHub. The original folder is the remote `stable` (push disabled on purpose).

While working here, builds install **beside** the released app:
- `app/build.gradle.kts`: applicationId `io.github.enesgithub.liquidsurf.next`
- `res/values/strings.xml`: app name "LiquidSurf Next"
- `res/xml/shortcuts.xml`: targetPackage `...liquidsurf.next`

When finalising: undo those three (commit 8de0265 and the shortcuts commit), copy the signing files
(`keystore.properties`, `keystore/`) from the original folder, build with the same signature, and bring the
work back into the original repo deliberately.

Work planned here (owner approved, 2026-12-15): site panel, swipe up on the address bar for tabs, tab search +
"Close Tabs Older Than a Week", toolbar customisation (buttons, hold actions, menu quick row).

## Extension Store and Greasy Fork (2026-12-15)
- The store sends the same user agent as a LiquidSurf tab, without the app name (owner's decision, commit 75bc54e).
- Greasy Fork still refuses its sorted lists and search to the app (403); only per-site listings answer. Sorted rows and search hide and come back by themselves if allowed.
- Review before finalising: keep or restore the "LiquidSurf/<version>" suffix; consider asking Greasy Fork for permission.
