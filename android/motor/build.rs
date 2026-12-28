//! La zlib de verdad va dentro: la del teléfono puede comprimir distinto y el APK no saldría idéntico.
fn main() {
    println!("cargo:rerun-if-changed=zlib");
    cc::Build::new().include("zlib").define("Z_PREFIX", None).define("STDC", None).flag_if_supported("-fvisibility=hidden").warnings(false)
        .files(["adler32", "crc32", "deflate", "inffast", "inflate", "inftrees", "trees", "zutil"].map(|f| format!("zlib/{f}.c"))).compile("tienda_z");
}
