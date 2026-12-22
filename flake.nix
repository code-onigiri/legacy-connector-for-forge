{
  description = "Legacy Connector Forge 1.20.1 development shell";

  inputs.nixpkgs.url = "github:NixOS/nixpkgs/nixos-unstable";

  outputs = { nixpkgs, ... }:
    let
      system = "x86_64-linux";
      pkgs = nixpkgs.legacyPackages.${system};
    in {
      devShells.${system}.default = pkgs.mkShellNoCC {
        packages = [ pkgs.jdk17 ];
        JAVA_HOME = "${pkgs.jdk17}";
        JAVA25_HOME = "${pkgs.jdk25}";
        GLFW_LIBRARY = "${pkgs.glfw3-minecraft}/lib/libglfw.so.3";
        LD_LIBRARY_PATH = "/run/opengl-driver/lib:${pkgs.lib.makeLibraryPath [ pkgs.libglvnd ]}";
      };
    };
}
