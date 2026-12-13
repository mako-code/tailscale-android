# Waymesh artwork

![Waymesh network globe and wordmark](../../metadata/en-US/images/featureGraphic.png)

[Product tour](https://github.com/mako-code/waymesh/releases/download/v1.0.0/Waymesh-tour.mp4) · [Vector mark](mark.svg) · [App icon](../../metadata/en-US/images/icon.png) · [Screenshots](../../metadata/en-US/images/phoneScreenshots) · [Press notes and copy](press.md) · [Listing](../../metadata/en-US)

The mark pairs a silhouette of Earth with a single satellite above the Mediterranean. Keep the coastlines transparent and the gap around the satellite clear. Use the supplied single-color silhouette on small surfaces.

In the app, Earth uses the Material primary color and the satellite uses tertiary. Android 12 and newer supply the selected device palette by default. Choose a different palette in **Settings → Appearance**. Earlier Android versions default to Alpine. The splash screen and widget follow the system. The launcher controls [themed icons](https://developer.android.com/develop/ui/compose/system/icon_design_adaptive) separately. The standard icon is mint and lime on evergreen.

[Natural Earth](https://www.naturalearthdata.com/downloads/110m-physical-vectors/110m-land/) supplies the public-domain land data used by the app and banner.

## Regenerate the artwork

The renderer reads the vector mark and the app’s projected globe points. It embeds the actual screenshots in the promotional SVG files. Keep videos, exported artwork and the ZIP outside the source repository. Use a disposable network with fictional names for every capture.

From the repository root, install the renderer in an isolated folder. Use Node.js, and Helvetica Neue or Arial.

```sh
studio="$(mktemp -d)"
npm install --prefix "$studio" --no-audit --no-fund @resvg/resvg-js@2.6.2
export NODE_PATH="$studio/node_modules"
node docs/brand/render.cjs --android
node docs/brand/render.cjs ../Waymesh-Android
(cd ../Waymesh-Android && zip -qr Waymesh-Press-Kit.zip Waymesh-Press-Kit -x '*.DS_Store')
```

Supply `Waymesh-Android.mp4` and eight 1080 × 2400 captures in the input directory. Name them `Waymesh-light.png`, `Waymesh-dark.png`, `Waymesh-device.png`, `Waymesh-ping.png`, `Waymesh-places.png`, `Waymesh-rule.png`, `Waymesh-settings.png` and `Waymesh-appearance.png`.

Run the Android option after changing [mark.svg](mark.svg). Keep the two filled paths in order, Earth first and satellite second, in the 66-unit viewport. Use absolute or relative SVG path commands supported by VectorDrawable. This step regenerates the two Compose layers, the status and Quick Settings masks, the adaptive icon and splash vectors, TV banner, store icon, feature graphic and repository banner. The launcher uses the same opaque foreground as its monochrome mask. The 51 dp globe fits in the 66 dp adaptive safe area.

The export command refreshes the README header, store listing images and a separate press kit with editable SVGs, PNGs, copy and video. Check text widths if the installed fonts differ.

## App colors

Iris, Lagoon and Coral use Material Color Utilities’ 2025 Expressive phone schemes. Dune and Solstice use custom pairs of tonal palettes. The generator maps the surface roles to Waymesh cards and preserves app-specific status colors. Alpine and the Android device palette live in `Theme.kt`. Choosing a palette changes the app without changing Android settings.

To regenerate the static color roles from the repository root, run the following.

```sh
studio="$(mktemp -d)"
npm install --prefix "$studio" --no-audit --no-fund @material/material-color-utilities@0.4.0 esbuild
NODE_PATH="$studio/node_modules" "$studio/node_modules/.bin/esbuild" docs/brand/palettes.mjs --bundle --platform=node --outfile="$studio/palettes.cjs"
node "$studio/palettes.cjs" > android/src/main/java/com/tailscale/ipn/ui/theme/PaletteColors.kt
(cd android && ./gradlew ktfmtFormatMain testDebugUnitTest --tests '*PaletteTest')
```
