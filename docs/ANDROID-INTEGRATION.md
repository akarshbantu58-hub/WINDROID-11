# WINDROID-11 Android integration contract

This document defines the boundary between the React companion UI and the native Kotlin/QEMU application. The companion currently runs as a browser frontend and **does not control QEMU**. Do not infer VM state from UI state or use mock boot progress.

## Recommended bridge

Expose a versioned, authenticated interface from the Android host (for example, a WebView JavaScript bridge restricted to the trusted bundled origin, or a loopback service bound only to localhost with an unpredictable per-session token). Never expose an unauthenticated QEMU control port to the LAN or internet.

Suggested contract: `window.windroidNative`.

```ts
type VmState = 'stopped' | 'starting' | 'running' | 'paused' | 'error'
type VmSnapshot = {
  bridgeVersion: 1
  vmState: VmState
  engineConnected: boolean
  guestDisplayConnected: boolean
  cpuCores: number
  memoryBytes: number
  diskBytes: number
  isoName?: string
  lastError?: { code: string; message: string; timestamp: string }
}
interface WindroidNative {
  getSnapshot(): Promise<VmSnapshot>
  subscribe(listener: (snapshot: VmSnapshot) => void): () => void
  selectIso(): Promise<{ displayName: string; uri: string; sizeBytes: number }>
  configure(config: { cpuCores: number; memoryBytes: number; resolution: string; scale: number; keyboardLayout: string; pointerMode: string }): Promise<void>
  start(): Promise<void>
  pause(): Promise<void>
  resume(): Promise<void>
  restart(): Promise<void>
  shutdown(): Promise<void>
  sendKey(key: string, action: 'down' | 'up'): Promise<void>
  getDisplayStream(): Promise<{ transport: 'surface' | 'websocket'; endpoint?: string }>
  getDiagnostics(): Promise<{ generatedAt: string; text: string }>
}
```

## Required native implementation

1. Implement the contract in Kotlin around the existing QubeVM/QEMU controller. The native controller is the source of truth for all VM states.
2. Use Android Storage Access Framework for ISO selection. Persist the URI permission and pass the content URI to the native staging layer; do not ask the browser to upload multi-gigabyte ISO files.
3. Validate the ISO and guest architecture before boot. Report preparation errors with stable error codes.
4. Implement lifecycle-safe start, pause, resume, restart and shutdown. Commands must be idempotent where possible and return explicit success/failure.
5. Publish real VM snapshots and diagnostic events. Never report `running` until QEMU confirms the guest process/session has started.
6. Deliver guest pixels through a native Android surface or a documented authenticated local stream. A web page cannot directly access QEMU's framebuffer.
7. Forward keyboard events with key-down/key-up pairs, including modifier release on focus loss. Map touch/pointer gestures deliberately.
8. Enforce bridge origin checks, input validation, command allowlists, request timeouts, and lifecycle cleanup. Do not expose filesystem paths, arbitrary shell commands, or arbitrary QEMU arguments to the web layer.

## Frontend integration behavior

- Until `window.windroidNative` exists and returns a compatible `bridgeVersion`, the app must show the native engine as disconnected.
- Settings in this companion are local preferences only. They are not applied to the Android VM until `configure()` succeeds.
- The ISO picker currently selects a browser-local file for display only. Native integration must replace it with `selectIso()`.
- The keyboard is a visual layout only until the native bridge supports key events.
- The display stays disconnected until the native host reports a live display connection.

## Suggested Android tests

- Bridge absent, incompatible version, timeout, permission denial and native process crash.
- ISO cancellation, unsupported file, revoked URI permission and low storage.
- Rapid repeated start/stop, activity recreation, background/foreground and device rotation.
- Guest display attach/detach and keyboard modifier release.
- Verify errors reach the diagnostic screen without leaking private file paths.
