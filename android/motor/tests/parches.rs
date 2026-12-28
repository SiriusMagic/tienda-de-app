#![cfg(feature = "crear")]
//! Un APK de mentira y su versión siguiente: el parche lo rehace igual, y uno roto nunca cuelga ni deja nada escrito.

use std::fs::{self, File};
use std::io::Write;
use std::path::PathBuf;

use tienda_motor::{aplica, apk, crea, zlib::Comprime};

struct Cosa<'a> { nombre: &'a str, datos: Vec<u8>, nivel: u8 } // nivel 0: sin comprimir

fn zip(cosas: &[Cosa]) -> Vec<u8> {
    let (mut z, mut indice) = (Vec::new(), Vec::new());
    for c in cosas {
        let mut d = Vec::new();
        if c.nivel == 0 { d = c.datos.clone() } else { let mut k = Comprime::new(c.nivel).unwrap(); k.mete(&c.datos, &mut d).unwrap(); k.acaba(&mut d).unwrap(); }
        let en = z.len() as u32; let mut comun = Vec::new();
        for x in [20u16, 0, if c.nivel == 0 { 0 } else { 8 }, 0, 0] { comun.extend(x.to_le_bytes()); }
        for x in [0u32, d.len() as u32, c.datos.len() as u32] { comun.extend(x.to_le_bytes()); }
        comun.extend((c.nombre.len() as u16).to_le_bytes()); comun.extend(0u16.to_le_bytes());
        z.extend(0x0403_4b50u32.to_le_bytes()); z.extend(&comun); z.extend(c.nombre.as_bytes()); z.extend(&d);
        indice.extend(0x0201_4b50u32.to_le_bytes()); indice.extend(20u16.to_le_bytes()); indice.extend(&comun);
        indice.extend([0; 10]); indice.extend(en.to_le_bytes()); indice.extend(c.nombre.as_bytes());
    }
    let en = z.len() as u32; z.extend(&indice);
    z.extend(0x0605_4b50u32.to_le_bytes()); z.extend([0; 4]);
    for x in [cosas.len() as u16; 2] { z.extend(x.to_le_bytes()); }
    z.extend((indice.len() as u32).to_le_bytes()); z.extend(en.to_le_bytes()); z.extend([0; 2]);
    z
}

struct Azar(u64);
impl Azar { fn da(&mut self, n: usize) -> usize { self.0 ^= self.0 << 13; self.0 ^= self.0 >> 7; self.0 ^= self.0 << 17; (self.0 % n as u64) as usize } }

fn codigo(r: &mut Azar, n: usize) -> Vec<u8> { let trozos: Vec<Vec<u8>> = (0..200).map(|_| (0..5 + r.da(30)).map(|_| r.da(256) as u8).collect()).collect(); let mut v = Vec::new(); while v.len() < n { v.extend(&trozos[r.da(200)]); } v }

fn sitio(n: &str) -> PathBuf { let d = std::env::temp_dir().join(format!("tienda-motor-{}-{n}", std::process::id())); fs::create_dir_all(&d).unwrap(); d }

/// Dos versiones: cambia algo del código, una imagen que nadie sabe volver a comprimir, una cosa nueva y otra que se va.
fn pareja() -> (Vec<u8>, Vec<u8>) {
    let mut r = Azar(42);
    let a = codigo(&mut r, 400_000); let mut b = a.clone();
    b.splice(100_000..100_010, codigo(&mut r, 900)); for _ in 0..500 { let i = r.da(b.len()); b[i] ^= 1; }
    let lib = codigo(&mut r, 150_000); let foto: Vec<u8> = (0..60_000).map(|_| r.da(256) as u8).collect();
    let viejo = zip(&[Cosa { nombre: "classes.dex", datos: a, nivel: 9 }, Cosa { nombre: "lib.so", datos: lib.clone(), nivel: 0 }, Cosa { nombre: "foto", datos: foto.clone(), nivel: 6 }, Cosa { nombre: "se-va", datos: vec![7; 9_000], nivel: 1 }]);
    let nuevo = zip(&[Cosa { nombre: "nuevo", datos: codigo(&mut r, 5_000), nivel: 6 }, Cosa { nombre: "classes.dex", datos: b, nivel: 6 }, Cosa { nombre: "foto", datos: foto, nivel: 6 }, Cosa { nombre: "vacio", datos: vec![], nivel: 9 }, Cosa { nombre: "lib.so", datos: lib, nivel: 0 }]);
    (viejo, nuevo)
}

#[test]
fn rehace_el_apk_igual() {
    let d = sitio("igual"); let (viejo, nuevo) = pareja();
    fs::write(d.join("a"), &viejo).unwrap(); fs::write(d.join("b"), &nuevo).unwrap();
    let p = crea::parche(&File::open(d.join("a")).unwrap(), &File::open(d.join("b")).unwrap()).unwrap();
    assert!(p.len() * 10 < nuevo.len(), "{} de {}", p.len(), nuevo.len());
    fs::write(d.join("p"), &p).unwrap();
    aplica(&d.join("a"), &d.join("p"), &d.join("s"), &d.join("c"), nuevo.len() as u64).unwrap();
    assert!(fs::read(d.join("c")).unwrap() == nuevo); assert!(!d.join("s").exists());
    // Un byte menos de tope: no se escribe de más, y no queda nada.
    assert!(aplica(&d.join("a"), &d.join("p"), &d.join("s"), &d.join("c"), nuevo.len() as u64 - 1).is_err());
    assert!(!d.join("c").exists() && !d.join("s").exists());
    // Con otro APK de base o lo que no es un APK, nunca sale el bueno.
    for otro in [nuevo.clone(), b"hola".to_vec(), vec![0; 70_000]] {
        fs::write(d.join("x"), otro).unwrap();
        assert!(aplica(&d.join("x"), &d.join("p"), &d.join("s"), &d.join("c"), 10 << 20).is_err() || fs::read(d.join("c")).unwrap() != nuevo);
    }
    fs::remove_dir_all(d).unwrap();
}

#[test]
fn lo_roto_no_cuelga_ni_llena_el_disco() {
    let d = sitio("roto"); let mut r = Azar(7);
    let viejo = zip(&[Cosa { nombre: "a", datos: codigo(&mut r, 6_000), nivel: 9 }, Cosa { nombre: "b", datos: codigo(&mut r, 2_000), nivel: 0 }]);
    let nuevo = zip(&[Cosa { nombre: "a", datos: codigo(&mut r, 6_000), nivel: 9 }, Cosa { nombre: "b", datos: codigo(&mut r, 3_000), nivel: 6 }]);
    fs::write(d.join("a"), &viejo).unwrap(); fs::write(d.join("b"), &nuevo).unwrap();
    let p = crea::parche(&File::open(d.join("a")).unwrap(), &File::open(d.join("b")).unwrap()).unwrap();
    let t = std::time::Instant::now(); let mut lento = std::time::Duration::ZERO;
    for i in 0..3_000 {
        let (que, base) = if i % 2 == 0 { ("p", &p) } else { ("a", &viejo) };
        let mut m = base.clone(); for _ in 0..1 + r.da(3) { let k = r.da(m.len()); m[k] = r.da(256) as u8; } if i % 5 == 0 { m.truncate(r.da(base.len())); }
        fs::write(d.join("a"), &viejo).unwrap(); fs::write(d.join("p"), &p).unwrap(); fs::write(d.join(que), &m).unwrap();
        let uno = std::time::Instant::now();
        let _ = std::panic::catch_unwind(|| match aplica(&d.join("a"), &d.join("p"), &d.join("s"), &d.join("c"), 100_000) {
            Ok(()) => assert!(fs::metadata(d.join("c")).unwrap().len() <= 100_000),
            Err(_) => assert!(!d.join("c").exists()),
        }).unwrap_or_else(|e| panic!("vuelta {i}: {:?}", e.downcast_ref::<String>()));
        lento = lento.max(uno.elapsed()); assert!(!d.join("s").exists());
    }
    println!("3.000 archivos rotos en {:?}, el más lento {lento:?}", t.elapsed());
    assert!(lento.as_secs() < 5);
    fs::remove_dir_all(d).unwrap();
}

#[test]
fn un_indice_falso_se_rechaza() {
    let d = sitio("indice"); let (z, _) = pareja();
    let prueba = |v: Vec<u8>| { File::create(d.join("z")).unwrap().write_all(&v).unwrap(); apk::entradas(&File::open(d.join("z")).unwrap()) };
    assert_eq!(3, prueba(z.clone()).unwrap().len());
    let i = z.len() - 22; let indice = u32::from_le_bytes(z[i + 16..i + 20].try_into().unwrap()) as usize;
    let mut v = z.clone(); v[i + 16..i + 20].copy_from_slice(&u32::MAX.to_le_bytes()); assert!(prueba(v).is_err());
    let mut v = z.clone(); v[indice + 20..indice + 24].copy_from_slice(&900_000u32.to_le_bytes()); assert!(prueba(v).is_err());
    let mut v = z.clone(); v[i + 10] = 200; assert!(prueba(v).is_err());
    fs::remove_dir_all(d).unwrap();
}
