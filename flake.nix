{
  description = "AESS - Automated Exam Scheduling System (SE302 Team 9)";

  inputs.nixpkgs.url = "github:NixOS/nixpkgs/nixos-unstable";

  outputs =
    { self, nixpkgs }:
    let
      systems = [
        "x86_64-linux"
        "aarch64-linux"
        "aarch64-darwin"
      ];
      forAllSystems = f: nixpkgs.lib.genAttrs systems (system: f nixpkgs.legacyPackages.${system});
    in
    {
      # nix build        -> ./result/bin/aess
      packages = forAllSystems (pkgs: rec {
        aess = pkgs.callPackage ./nix/package.nix { };
        default = aess;
      });

      # nix run
      apps = forAllSystems (pkgs: {
        default = {
          type = "app";
          program = "${self.packages.${pkgs.stdenv.hostPlatform.system}.default}/bin/aess";
          meta.description = "Start AESS";
        };
      });

      # nix develop      -> JDK 21 + Maven, ready for `mvn clean verify` and `mvn javafx:run`
      devShells = forAllSystems (
        pkgs:
        let
          aess = self.packages.${pkgs.stdenv.hostPlatform.system}.default;
          inherit (aess.passthru) jdk maven runtimeLibs;
          inherit (pkgs) lib stdenv;
        in
        {
          default = pkgs.mkShell {
            packages = [
              jdk
              maven
              pkgs.git
              pkgs.nixfmt
            ];

            JAVA_HOME = jdk.home;

            # JavaFX loads GTK, OpenGL, fonts etc. at run time (mvn javafx:run).
            LD_LIBRARY_PATH = lib.optionalString stdenv.hostPlatform.isLinux (lib.makeLibraryPath runtimeLibs);

            # GTK file dialogs crash without the GSettings schemas.
            shellHook = lib.optionalString stdenv.hostPlatform.isLinux ''
              export XDG_DATA_DIRS="${pkgs.gsettings-desktop-schemas}/share/gsettings-schemas/${pkgs.gsettings-desktop-schemas.name}:${pkgs.gtk3}/share/gsettings-schemas/${pkgs.gtk3.name}''${XDG_DATA_DIRS:+:$XDG_DATA_DIRS}"
            '';
          };
        }
      );

      # nix flake check  -> builds the package, which runs all unit tests
      checks = forAllSystems (pkgs: {
        aess = self.packages.${pkgs.stdenv.hostPlatform.system}.default;
      });

      formatter = forAllSystems (pkgs: pkgs.nixfmt);
    };
}
