//! `parche crea <viejo.apk> <nuevo.apk> <parche>` y `parche aplica <viejo.apk> <parche> <nuevo.apk>` (tools/parches.py).

use std::fs::File;
use std::path::{Path, PathBuf};

fn main() -> std::io::Result<()> {
    let a: Vec<PathBuf> = std::env::args_os().skip(1).map(PathBuf::from).collect();
    match (a.first().and_then(|x| x.to_str()), a.len()) {
        (Some("crea"), 4) => std::fs::write(&a[3], tienda_motor::crea::parche(&File::open(&a[1])?, &File::open(&a[2])?)?),
        (Some("aplica"), 4) => tienda_motor::aplica(&a[1], &a[2], Path::new(&format!("{}.suelto", a[3].display())), &a[3], 300 << 20),
        _ => { eprintln!("parche crea <viejo> <nuevo> <parche> | parche aplica <viejo> <parche> <nuevo>"); std::process::exit(2) }
    }
}
