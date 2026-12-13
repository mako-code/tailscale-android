![Waymesh — Your devices, one network. A dotted globe connects four points.](docs/images/waymesh.png)

# Waymesh for Android

Waymesh is an independent Android client for [Tailscale](https://tailscale.com/). Find a computer on your private network, check how it connects and send it a file from your phone.

**Development preview** · Android 8+ · [Build](docs/building.md) · [Test results](docs/verification.md) · [Roadmap](ROADMAP.md) · [Press kit](docs/brand/README.md)

<p align="center">
  <img src="metadata/en-US/images/phoneScreenshots/1.png" width="31%" alt="Light home screen with four devices, connection status and exit node">
  <img src="metadata/en-US/images/phoneScreenshots/2.png" width="31%" alt="Dark home screen with home-nas pinned and highlighted on the globe">
  <img src="metadata/en-US/images/phoneScreenshots/4.png" width="31%" alt="Ping history for office-pc with ten replies and a direct connection">
</p>

## Everyday use

- **Find a device.** Search right above the device list by name, owner, IP or full DNS name. Use the sliders to sort by name or put online devices first. Choose **Online only** to hide offline devices. **Default** restores your pinned order. Tap the copy icon for an address or open a device to ping it or send a file with Taildrop.
- **See where traffic goes.** Check VPN status and the selected exit node together. Review DNS, subnet routes and which apps use the VPN.
- **Check a connection.** Ping a device to see latency and the path each reply took. Stop early or run it again. Under **Settings → Network health**, review a short summary before copying it. The summary leaves out names, addresses, warning text and logs.
- **Make it yours.** Follow the system theme or choose light or dark. In **Settings → Appearance**, pick Iris, Lagoon or Coral from Material 3 Expressive, or try Alpine, Dune and Solstice. Solstice adds optional snowfall around the globe. Android 12 and newer can also follow your device colors. Motion adapts to your display, pauses in Battery Saver and settles after a few seconds. Turn it off under **Settings → Appearance**. See the [120 Hz test results](docs/verification.md#signed-in-motion-on-pixel-7-pro).

Drag sideways on the globe to spin it, then move up or down to tilt it. Double-tap the dotted surface to reset the view. A vertical swipe scrolls the page. Up to four device labels stay in place as you rotate the globe. Their positions are illustrative and do not reveal device locations.

## Connection controls · preview

Tap the connection status on Home or open **Settings → Connection controls**.

- **Take a break.** On Android 10+, pause for 15 minutes or an hour. Reconnect early or choose **Stay disconnected** to cancel automatic resume. Android can delay or prevent background starts.
- **Switch routes.** Choose favorite exit nodes for Home. Save the current exit node, network DNS preference and app selection as a profile, then review it before applying. The app selection affects all accounts.
- **Automate connections.** Request a connection on cellular or Wi-Fi changes while Waymesh is running. You can skip a named Wi-Fi network. Android may hide its name without location access. Unknown names still trigger a connection. Rules never disconnect based on a network name. A manual disconnect or **Stay disconnected** suspends automatic connections from network rules and Places across the app. Connect manually to restore them, or choose **Resume rules** to wait for the next event.
- **Investigate problems.** Network health offers a next action and an on-demand check. Review connection counts, direct and relayed ping replies and app traffic. Optional local history keeps up to 50 events. Turning history off clears it.

**Android Private DNS.** On an unmanaged split connection with a named Private DNS provider, Waymesh leaves DNS to Android. **Smart DNS** matches short names and full MagicDNS names against visible devices locally. Open Search or Settings → DNS settings → Look up a device. Select a match to ping it or copy its IP for other apps. This does not change system DNS, install a DNS-only VPN or send your query to a DNS provider. Android keeps handling public lookups after disconnect. The saved Tailscale DNS preference applies again when you return to Automatic. Exit nodes and managed configurations keep their own DNS behavior.

Open device details to save a web bookmark. To retry a failed Taildrop file, tap the recipient while the share screen is open and choose the file. Add the **Waymesh** widget from your launcher for status and quick connection controls.

See the [preview scope and verification checklist](docs/feature-priorities.md) before relying on automation.

## Try it

Waymesh will distribute signed Android APKs exclusively through GitHub Releases. The first release is still in preparation. To build for an ARM64 phone now, set up the [build environment](docs/building.md) and run these commands from the repository root.

```sh
make tailscale-debug GOMOBILE_TARGET=android/arm64
adb install -r tailscale-debug.apk
```

Choose **Get Started → Allow VPN access**, review Android’s prompt, then choose **Sign in with Tailscale**. The account page opens in a browser tab inside Waymesh when supported. Close the tab if it stays open. Use **Other sign-in options** for an alternate server or auth key. If you skip setup or update from a previous version, choose **Guided setup** on the signed-out screen. The app ID is `app.waymesh.android`. You can install it alongside the official client. Android allows one active VPN per user or profile, so connecting may replace your current VPN.

If the network requires device approval, Waymesh waits before routing traffic. Open the admin console or ask an administrator to approve this device. When sign-in stalls, check the hostname in the retry message against your DNS filter log. Waymesh uses your existing DNS settings.

**Live connection status** is optional. In **Settings → Notifications**, enable the **Status bar chip** on Android 16 or newer to request a **VPN ON** indicator beside the clock while Waymesh is in the background. Android controls when it appears. Tap the chip to disconnect or turn the chip off while staying connected. **Connection timer** adds elapsed time to the VPN notification independently. Both options start off. You can finish setup without granting notification permission.

**External automation** starts off. Enable **Allow control from other apps** under **Settings → Connection controls** only if you trust every installed app to request VPN or exit-node changes. Waymesh widgets, shortcuts, notifications and Places work with this switch off.

**Privacy** · Read the [Waymesh privacy notice](android/src/main/res/raw/waymesh_privacy.txt) or open it offline in **About Waymesh**. Remote client logging starts off on unmanaged installations. Managed devices can require logging.

## Places · experimental

Under **Settings → Places**, search for an address or landmark, enter decimal coordinates such as `52.516, 13.377`, or choose **Use current location**. Select a result, give it a name, set a radius and choose what happens when you arrive or leave. For example, leave the VPN unchanged on arrival and request a connection on departure. Saving a rule does not switch the VPN.

Address suggestions use Android’s geocoder. Your provider may receive the search text. A complete coordinate pair is parsed locally. Monitoring requires Google Play services, precise location and background access. Waymesh keeps saved areas on the phone and uses system geofencing without recording a trip history. You can pause or forget each rule. Automatic disconnection requires Android 10 or later and respects always-on and managed VPN restrictions.

**Events may be delayed or missed.** Keep the VPN on manually when uninterrupted routing matters. See [verification limits](docs/verification.md#places) before relying on automation.

## Project

[Contribute](CONTRIBUTING.md) · [Browse the source artwork](docs/brand/mark.svg) · [License](LICENSE) · [Patents](PATENTS)

Waymesh builds on [tailscale/tailscale-android](https://github.com/tailscale/tailscale-android) and uses the Tailscale network engine. It is an independent community fork. Tailscale Inc. does not publish or support Waymesh. WireGuard is a registered trademark of Jason A. Donenfeld.
