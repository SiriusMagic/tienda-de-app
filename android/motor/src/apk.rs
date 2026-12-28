//! Dónde está cada cosa comprimida dentro de un APK (un ZIP), y el mismo APK con todo descomprimido.

use std::fs::File;
use std::io::{self, Write};
use std::os::unix::fs::FileExt;

use crate::{mal, zlib::Descomprime};

/// Una entrada comprimida: dónde empiezan sus datos, cuánto ocupan y cuánto miden sin comprimir.
#[derive(Clone, Debug, PartialEq)]
pub struct Entrada { pub desde: u64, pub ocupa: u64, pub mide: u64 }

const TROZO: usize = 64 * 1024;
/// Un APK no trae tantas; sin tope, un índice falso reservaría memoria sin fin.
const ENTRADAS: usize = 65_535;

fn n16(d: &[u8], o: usize) -> u64 { u16::from_le_bytes([d[o], d[o + 1]]) as u64 }
fn n32(d: &[u8], o: usize) -> u64 { u32::from_le_bytes([d[o], d[o + 1], d[o + 2], d[o + 3]]) as u64 }

/// Las entradas comprimidas, en el orden del archivo. Falla si el índice no cuadra con el archivo.
pub fn entradas(f: &File) -> io::Result<Vec<Entrada>> {
    let largo = f.metadata()?.len();
    if largo < 22 { return Err(mal("no es un APK")) }
    let cabe = largo.min(22 + 65_535);
    let mut cola = vec![0; cabe as usize];
    f.read_exact_at(&mut cola, largo - cabe)?;
    let e = (0..=cola.len() - 22).rev().find(|&i| n32(&cola, i) == 0x0605_4b50).ok_or_else(|| mal("no es un APK"))?;
    let (cuantas, mide, desde) = (n16(&cola, e + 10) as usize, n32(&cola, e + 12), n32(&cola, e + 16));
    if cuantas > ENTRADAS || desde + mide > largo { return Err(mal("índice falso")) }
    let mut d = vec![0; mide as usize];
    f.read_exact_at(&mut d, desde)?;
    let mut p = 0; let mut v = Vec::with_capacity(cuantas);
    for _ in 0..cuantas {
        if p + 46 > d.len() || n32(&d, p) != 0x0201_4b50 { return Err(mal("índice falso")) }
        if n16(&d, p + 10) == 8 {
            let mut h = [0; 30]; let cabeza = n32(&d, p + 42);
            f.read_exact_at(&mut h, cabeza)?;
            v.push(Entrada { desde: cabeza + 30 + n16(&h, 26) + n16(&h, 28), ocupa: n32(&d, p + 20), mide: n32(&d, p + 24) });
        }
        p += 46 + (n16(&d, p + 28) + n16(&d, p + 30) + n16(&d, p + 32)) as usize;
    }
    v.sort_by_key(|e| e.desde);
    let mut fin = 0;
    for e in &v { if e.desde < fin { return Err(mal("entradas encimadas")) } fin = e.desde + e.ocupa; }
    if fin > desde { return Err(mal("índice falso")) }
    Ok(v)
}

/// Copia `n` bytes de `f` desde `en`.
pub fn copia(f: &File, mut en: u64, mut n: u64, a: &mut dyn Write) -> io::Result<()> {
    let mut b = vec![0; TROZO];
    while n > 0 { let k = n.min(TROZO as u64) as usize; f.read_exact_at(&mut b[..k], en)?; a.write_all(&b[..k])?; en += k as u64; n -= k as u64; }
    Ok(())
}

/// Cuenta lo escrito y corta al pasarse: un archivo pequeño no puede llenar el teléfono.
pub struct Tope<W> { pub a: W, pub queda: u64 }
impl<W: Write> Write for Tope<W> {
    fn write(&mut self, d: &[u8]) -> io::Result<usize> {
        self.queda = self.queda.checked_sub(d.len() as u64).ok_or_else(|| mal("demasiado grande"))?;
        self.a.write_all(d)?; Ok(d.len())
    }
    fn flush(&mut self) -> io::Result<()> { self.a.flush() }
}

/// Descomprime la entrada `e` de `f`; tiene que medir justo lo que dice.
pub fn descomprime(f: &File, e: &Entrada, a: &mut dyn Write) -> io::Result<()> {
    let mut a = Tope { a, queda: e.mide }; let mut z = Descomprime::new()?;
    let (mut en, mut n, mut fin) = (e.desde, e.ocupa, false); let mut b = vec![0; TROZO];
    while n > 0 {
        let k = n.min(TROZO as u64) as usize; f.read_exact_at(&mut b[..k], en)?;
        if fin { return Err(mal("sobran datos")) }
        fin = z.mete(&b[..k], &mut a)?; en += k as u64; n -= k as u64;
    }
    if fin && a.queda == 0 { Ok(()) } else { Err(mal("entrada dañada")) }
}

/// El APK entero con `es` sin comprimir, que es como se parecen dos versiones.
pub fn abierto(f: &File, es: &[Entrada], a: &mut dyn Write) -> io::Result<()> {
    let mut p = 0;
    for e in es { copia(f, p, e.desde - p, a)?; descomprime(f, e, a)?; p = e.desde + e.ocupa; }
    copia(f, p, f.metadata()?.len() - p, a)
}
