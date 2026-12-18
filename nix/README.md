# Building AESS with Nix

The flake works on any Linux distribution with Nix (x86_64 and ARM) and on
Apple-silicon macOS. You need Nix with flakes enabled
(`experimental-features = nix-command flakes`). Nothing else needs to be
installed: JDK 21, Maven and the libraries JavaFX needs all come from Nix.

| Command | What it does |
|---|---|
| `nix develop` | Shell with JDK 21 and Maven; run `mvn clean verify` and `mvn javafx:run` as usual |
| `nix build` | Builds AESS (runs all unit tests); the app is `./result/bin/aess` |
| `nix run` | Builds if needed and starts AESS |
| `nix flake check` | Builds and tests, as CI would |
| `nix fmt` | Formats the Nix files |

Without cloning first: `nix run github:nix-enthusiast/se302-project`.

With [direnv](https://direnv.net/), put `use flake` in an `.envrc` to enter the
dev shell automatically (the `.envrc` is not committed).

## The Maven dependency hash (`mvnHash`)

Nix builds without network access, so Maven's downloads are fetched in a
separate step whose result must match a known hash. JavaFX ships different
native jars per platform, so **each platform has its own hash** in
`nix/package.nix`:

```nix
mvnHashes = {
  x86_64-linux = lib.fakeHash;
  aarch64-linux = lib.fakeHash;
  aarch64-darwin = lib.fakeHash;
};
```

While a hash is `lib.fakeHash`, `nix build` stops with:

```
error: hash mismatch in fixed-output derivation '...-maven-deps-aess-1.0.0.drv':
         specified: sha256-AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=
            got:    sha256-...
```

Copy the `got:` value into the line for your platform, then run `nix build` again
and commit the change. Whoever first builds on a platform does this once.

**When `pom.xml` changes its dependencies**, set the hashes back to
`lib.fakeHash` and repeat. Otherwise Nix may reuse the old download and the
offline build fails with a missing artifact.

## Package layout

```
result/
├── bin/aess                  wrapper: JDK 21 + classpath + GTK/OpenGL libraries
└── share/aess/
    ├── app/                  aess-1.0.0.jar and its runtime dependencies
    ├── docs/help/            offline Help (same place as in the Windows install)
    └── samples/              sample input files
```

## Troubleshooting

- **No window, or OpenGL errors, on a non-NixOS distribution:** JavaFX falls back
  to software rendering if the host's GPU driver can't be used from Nix. To force
  software rendering: `JDK_JAVA_OPTIONS=-Dprism.order=sw nix run`.
- **Extra Java options** (more memory, debugging): put them in `JDK_JAVA_OPTIONS`.
- **Build fails while running tests:** the same tests run with `mvn clean verify`
  inside `nix develop`, which is easier to debug.
