# WINDROID-11 Companion

A responsive React + TypeScript + Tailwind companion interface for the WINDROID-11 Android VM project.

## Run locally

```bash
cd companion
npm install
npm run dev
```

Create a production build with `npm run build`; Vite writes the static site to `dist/`. Deploy that folder to any static hosting provider.

## Current capabilities

- Responsive dashboard and page navigation.
- Dark/light theme and persistent local preferences.
- CPU, RAM, display, pointer and keyboard configuration preferences.
- Browser-local ISO filename selection (not uploaded or passed to Android).
- Diagnostic event list and copyable report.
- Guest display disconnected state and touch keyboard layout.
- Explicit native-engine disconnected state; VM actions never fake a boot.

## Not implemented in this web companion

The web frontend cannot start QEMU, access Android Storage Access Framework URIs, allocate the Android VM disk, stream the guest framebuffer, or inject keys into a native guest. Those require the Kotlin Android host and are specified in [the integration contract](../docs/ANDROID-INTEGRATION.md).

## Quality checks

`npm run build` performs TypeScript checking and a Vite production build. Manual device testing is still required for WebView behavior, Android bridge security, and native QEMU integration.
