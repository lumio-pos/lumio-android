# Lumio Android

The Android apps of Lumio: a cashier app for tablets and point-of-sale devices, and an owner app for phones.

The owner app runs, the cashier app has no screens yet. To install a debug build of the owner app on a phone or an emulator:

```
./gradlew :app-owner:installDebug
```

It talks to `https://api.lumiopos.com`.

Where to start:

- `CONTRIBUTING.md`: how to work in this repository.
- `docs/README.md`: the stack, the research and the open questions.
- `CLAUDE.md`: the fixed decisions.
