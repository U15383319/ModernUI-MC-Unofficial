# Modern UI: Rewind (Minecraft 1.7.10)

An unofficial **Minecraft 1.7.10** port of [Modern UI for Minecraft](https://github.com/BloCamLimb/ModernUI-MC) by BloCamLimb, built on the GTNH `ExampleMod1.7.10` (GTNHGradle + UniMixins) toolchain.

> **Client-side only** — compatible with both standard **Forge 1.7.10 (Java 8)** and **LWJGL3ify (Java 17–25)**.

## Requirements

- Minecraft **1.7.10** with Forge `10.13.4.1614`
- **[UniMixins](https://github.com/LegacyModdingMC/UniMixins)** (required)

## Building

```bash
./gradlew build
```

Run client in Java 8 (Forge) or Java 21+ (LWJGL3ify):

```bash
./gradlew runClient
./gradlew runClient21
```

## License

Licensed under **[LGPL-3.0-or-later](LICENSE)**. See [LICENSE](LICENSE) and [THIRD_PARTY_NOTICES.txt](THIRD_PARTY_NOTICES.txt).
