# Nix package for AESS. Built with Maven, fully offline after the dependency fetch.
#
# Maven downloads are a fixed-output derivation, so each platform needs the hash of its
# dependency set (JavaFX ships different native jars per OS/CPU). When a hash below is
# lib.fakeHash, `nix build` fails once and prints "got: sha256-..."; paste that value here.
{
  lib,
  stdenv,
  maven,
  jdk21,
  jdk21_headless,
  makeWrapper,
  wrapGAppsHook3,
  gsettings-desktop-schemas,

  # JavaFX native libraries load these at run time on Linux
  glib,
  gtk3,
  pango,
  cairo,
  gdk-pixbuf,
  atk,
  harfbuzz,
  freetype,
  fontconfig,
  libGL,
  libx11,
  libxext,
  libxi,
  libxrender,
  libxrandr,
  libxcursor,
  libxtst,
  libxxf86vm,
  libxt,
  alsa-lib,
  libxml2,
  libxslt,
  zlib,
}:

let
  mvnHashes = {
    x86_64-linux = lib.fakeHash;
    aarch64-linux = lib.fakeHash;
    aarch64-darwin = "sha256-1164fIeeg/Ky1d9udOSS9Mqcjg1q6S1kUVnChpzeFQY=";
  };

  jdk = jdk21;
  maven' = maven.override { jdk_headless = jdk21_headless; };

  runtimeLibs = lib.optionals stdenv.hostPlatform.isLinux [
    glib
    gtk3
    pango
    cairo
    gdk-pixbuf
    atk
    harfbuzz
    freetype
    fontconfig
    libGL
    libx11
    libxext
    libxi
    libxrender
    libxrandr
    libxcursor
    libxtst
    libxxf86vm
    libxt
    alsa-lib
    libxml2
    libxslt
    zlib
    stdenv.cc.cc.lib
  ];

  mainClass = "edu.ieu.se302.examscheduler.AppLauncher";
in
maven'.buildMavenPackage {
  pname = "aess";
  version = "1.0.0";

  # Only what the build needs, so editing e.g. the README does not trigger a rebuild.
  src = lib.fileset.toSource {
    root = ../.;
    fileset = lib.fileset.unions [
      ../pom.xml
      ../src
      ../docs/help
      ../samples
    ];
  };

  mvnHash = mvnHashes.${stdenv.hostPlatform.system} or lib.fakeHash;

  # Unit tests run during the build (set to false only to debug a broken build).
  doCheck = true;

  nativeBuildInputs = [ makeWrapper ] ++ lib.optionals stdenv.hostPlatform.isLinux [ wrapGAppsHook3 ];
  buildInputs = lib.optionals stdenv.hostPlatform.isLinux [
    gtk3
    gsettings-desktop-schemas
  ];
  # We wrap `java` ourselves (in postFixup) and add the GTK variables there.
  dontWrapGApps = true;

  # Same layout as the Windows app image: jars in app/, Help in docs/help, samples next to it.
  installPhase = ''
    runHook preInstall

    mkdir -p $out/share/aess/app $out/share/aess/docs $out/bin
    cp target/dist/*.jar $out/share/aess/app/
    cp -r docs/help $out/share/aess/docs/help
    cp -r samples $out/share/aess/samples
    find $out/share/aess -name .gitkeep -delete

    runHook postInstall
  '';

  postFixup = ''
    classpath=$(printf '%s:' "$out"/share/aess/app/*.jar)
    wrapperArgs=(--add-flags "-cp ''${classpath%:} ${mainClass}")
  ''
  + lib.optionalString stdenv.hostPlatform.isLinux ''
    wrapperArgs+=("''${gappsWrapperArgs[@]}")
    wrapperArgs+=(--prefix LD_LIBRARY_PATH : "${lib.makeLibraryPath runtimeLibs}")
  ''
  + ''
    makeWrapper ${lib.getExe' jdk "java"} "$out/bin/aess" "''${wrapperArgs[@]}"
  '';

  passthru = {
    inherit jdk runtimeLibs;
    maven = maven';
  };

  meta = {
    description = "Automated Exam Scheduling System: conflict-free exam timetables from classroom and enrolment files";
    homepage = "https://github.com/nix-enthusiast/se302-project";
    license = lib.licenses.bsd3;
    mainProgram = "aess";
    platforms = [
      "x86_64-linux"
      "aarch64-linux"
      "aarch64-darwin"
    ];
  };
}
