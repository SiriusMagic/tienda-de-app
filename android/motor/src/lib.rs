//! Motor de Tienda: con el APK instalado y un parche pequeño rehace el APK nuevo, byte por byte, sin bajarlo entero.
//!
//! El parche compara los dos APK **sin comprimir** (así una clase cambiada no cambia todo lo que va detrás) y al final
//! vuelve a comprimir cada cosa con la misma zlib y el mismo nivel. Quien llama comprueba el SHA-256 y la firma: aquí no
//! se decide si algo se puede instalar. Todo va a trozos, así que la memoria no crece con el tamaño de la app.
//!
//! Formato: `TIENDAP1`, tres largos u32 y tres flujos LZMA: órdenes (qué se vuelve a comprimir, cuánto mide todo,
//! dónde se empieza en el viejo y, por cada tramo, cuánto se suma, cuánto se añade y cuánto se salta en el viejo), diferencias y añadidos (la idea de bsdiff).

pub mod apk;
#[cfg(feature = "crear")]
pub mod crea;
mod puente;
pub mod zlib;

use std::fs::File;
use std::io::{self, BufWriter, Read, Write};
use std::os::unix::fs::FileExt;
use std::path::Path;

use apk::Tope;
use lzma_rust2::LzmaReader;
use zlib::Comprime;

pub(crate) const MARCA: &[u8; 8] = b"TIENDAP1";
/// Diccionario de cada flujo: es lo que manda en la memoria (tres a la vez).
pub(crate) const DICCIONARIO: u32 = 8 << 20;
/// Lo más que puede ocupar un APK sin comprimir.
pub const ABIERTO: u64 = 1 << 30;
const TROZO: usize = 64 * 1024;

pub(crate) fn mal(que: &str) -> io::Error { io::Error::new(io::ErrorKind::InvalidData, que) }

/// Lo que se vuelve a comprimir: cuánto va antes tal cual, cuánto mide y con qué nivel.
pub(crate) struct Vuelve { pub antes: u64, pub mide: u64, pub nivel: u8 }

/// Recibe el APK sin comprimir y escribe el APK de verdad.
struct Rehace<W: Write> { a: W, faltan: std::vec::IntoIter<Vuelve>, ahora: Option<Vuelve>, z: Option<Comprime> }
impl<W: Write> Rehace<W> {
    fn new(v: Vec<Vuelve>, a: W) -> Self { let mut faltan = v.into_iter(); let ahora = faltan.next(); Rehace { a, faltan, ahora, z: None } }
    fn mete(&mut self, mut d: &[u8]) -> io::Result<()> {
        while !d.is_empty() {
            let Some(v) = &mut self.ahora else { return self.a.write_all(d) };
            if self.z.is_none() {
                let k = v.antes.min(d.len() as u64) as usize;
                self.a.write_all(&d[..k])?; v.antes -= k as u64; d = &d[k..];
                if v.antes > 0 { return Ok(()) }
                self.z = Some(Comprime::new(v.nivel)?);
            }
            let k = v.mide.min(d.len() as u64) as usize;
            if let Some(z) = &mut self.z { z.mete(&d[..k], &mut self.a)?; }
            v.mide -= k as u64; d = &d[k..];
            if v.mide == 0 { if let Some(z) = self.z.take() { z.acaba(&mut self.a)?; } self.ahora = self.faltan.next(); }
        }
        Ok(())
    }
    fn acaba(self) -> io::Result<W> { if self.ahora.is_none() && self.z.is_none() { Ok(self.a) } else { Err(mal("parche corto")) } }
}

fn n64(r: &mut impl Read) -> io::Result<u64> { let mut b = [0; 8]; r.read_exact(&mut b)?; Ok(u64::from_le_bytes(b)) }

/// Rehace en `nuevo` el APK con `viejo` y `parche`. `suelto` es un archivo de trabajo (se borra). Nunca escribe más de `tope`.
pub fn aplica(viejo: &Path, parche: &Path, suelto: &Path, nuevo: &Path, tope: u64) -> io::Result<()> {
    let r = abre_y_rehace(viejo, parche, suelto, nuevo, tope);
    let _ = std::fs::remove_file(suelto);
    if r.is_err() { let _ = std::fs::remove_file(nuevo); }
    r
}

fn abre_y_rehace(viejo: &Path, parche: &Path, suelto: &Path, nuevo: &Path, tope: u64) -> io::Result<()> {
    let p = std::fs::read(parche)?;
    if p.len() < 20 || &p[..8] != MARCA { return Err(mal("no es un parche")) }
    let largo = |i: usize| u32::from_le_bytes([p[8 + i * 4], p[9 + i * 4], p[10 + i * 4], p[11 + i * 4]]) as usize;
    let (a, b, c) = (largo(0), largo(1), largo(2));
    if (20u64 + a as u64 + b as u64 + c as u64) != p.len() as u64 { return Err(mal("parche cortado")) }
    let abre = |d| LzmaReader::new_mem_limit(d, DICCIONARIO / 1024 + 4096, None);
    let mut ordenes = abre(&p[20..20 + a])?; let mut difs = abre(&p[20 + a..20 + a + b])?; let mut mas = abre(&p[20 + a + b..])?;

    let cuantas = n64(&mut ordenes)?;
    if cuantas > 65_535 { return Err(mal("parche falso")) }
    let mut v = Vec::with_capacity(cuantas as usize);
    for _ in 0..cuantas {
        let (antes, mide, nivel) = (n64(&mut ordenes)?, n64(&mut ordenes)?, n64(&mut ordenes)?);
        if !(1..=9).contains(&nivel) || mide > ABIERTO { return Err(mal("parche falso")) }
        v.push(Vuelve { antes, mide, nivel: nivel as u8 });
    }

    let apk = File::open(viejo)?;
    let mut w = Tope { a: BufWriter::new(File::create(suelto)?), queda: ABIERTO };
    apk::abierto(&apk, &apk::entradas(&apk)?, &mut w)?;
    w.flush()?;
    let base = File::open(suelto)?; let mide = base.metadata()?.len();

    let mut sale = Rehace::new(v, Tope { a: BufWriter::new(File::create(nuevo)?), queda: tope });
    let (mut falta, mut en) = (n64(&mut ordenes)?, n64(&mut ordenes)? as i64);
    if falta > ABIERTO { return Err(mal("parche falso")) }
    let (mut x, mut y) = (vec![0; TROZO], vec![0; TROZO]);
    while falta > 0 {
        let (suma, extra, salta) = (n64(&mut ordenes)?, n64(&mut ordenes)?, n64(&mut ordenes)? as i64);
        let tramo = suma.checked_add(extra).filter(|&t| t > 0 && t <= falta).ok_or_else(|| mal("parche falso"))?;
        falta -= tramo;
        if en < 0 || en as u64 > mide || suma > mide - en as u64 { return Err(mal("parche falso")) }
        let mut n = suma;
        while n > 0 {
            let k = n.min(TROZO as u64) as usize;
            base.read_exact_at(&mut x[..k], en as u64)?; difs.read_exact(&mut y[..k])?;
            for (x, y) in x[..k].iter_mut().zip(&y[..k]) { *x = x.wrapping_add(*y); }
            sale.mete(&x[..k])?; en += k as i64; n -= k as u64;
        }
        n = extra;
        while n > 0 { let k = n.min(TROZO as u64) as usize; mas.read_exact(&mut y[..k])?; sale.mete(&y[..k])?; n -= k as u64; }
        en = en.checked_add(salta).ok_or_else(|| mal("parche falso"))?;
    }
    sale.acaba()?.flush()
}
