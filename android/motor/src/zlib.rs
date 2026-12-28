//! Puente mínimo con la zlib que va dentro (`zlib/`, sin cambios): comprimir y descomprimir «deflate» a trozos.

use std::io::{self, Write};
use std::os::raw::{c_char, c_int, c_uint, c_ulong, c_void};

#[repr(C)]
struct Flujo {
    next_in: *const u8, avail_in: c_uint, total_in: c_ulong,
    next_out: *mut u8, avail_out: c_uint, total_out: c_ulong,
    msg: *const c_char, state: *mut c_void, zalloc: *mut c_void, zfree: *mut c_void, opaque: *mut c_void,
    data_type: c_int, adler: c_ulong, reserved: c_ulong,
}

extern "C" {
    fn z_deflateInit2_(s: *mut Flujo, nivel: c_int, metodo: c_int, ventana: c_int, memoria: c_int, modo: c_int, version: *const c_char, tam: c_int) -> c_int;
    fn z_deflate(s: *mut Flujo, flush: c_int) -> c_int;
    fn z_deflateEnd(s: *mut Flujo) -> c_int;
    fn z_inflateInit2_(s: *mut Flujo, ventana: c_int, version: *const c_char, tam: c_int) -> c_int;
    fn z_inflate(s: *mut Flujo, flush: c_int) -> c_int;
    fn z_inflateEnd(s: *mut Flujo) -> c_int;
}

const VERSION: &[u8] = b"1\0"; // zlib solo mira la primera cifra
const TROZO: usize = 64 * 1024;
const FIN: c_int = 1;
fn mal(que: &str) -> io::Error { io::Error::new(io::ErrorKind::InvalidData, que) }

/// Un flujo de zlib: se libera solo. En una caja porque zlib guarda su dirección.
struct Z { s: Box<Flujo>, comprime: bool, sale: Vec<u8> }

impl Z {
    fn new(nivel: Option<u8>) -> io::Result<Z> {
        let nulo = std::ptr::null_mut();
        let mut s = Box::new(Flujo { next_in: std::ptr::null(), avail_in: 0, total_in: 0, next_out: std::ptr::null_mut(), avail_out: 0, total_out: 0,
            msg: std::ptr::null(), state: nulo, zalloc: nulo, zfree: nulo, opaque: nulo, data_type: 0, adler: 0, reserved: 0 });
        let tam = std::mem::size_of::<Flujo>() as c_int;
        // SAFETY: `s` tiene la forma de z_stream (zlib comprueba el tamaño), con los reservadores a cero (malloc/free) y vive hasta `drop`.
        let r = unsafe {
            match nivel {
                Some(n) => z_deflateInit2_(&mut *s, n as c_int, 8, -15, 8, 0, VERSION.as_ptr().cast(), tam),
                None => z_inflateInit2_(&mut *s, -15, VERSION.as_ptr().cast(), tam),
            }
        };
        if r != 0 { return Err(mal("zlib")) }
        Ok(Z { s, comprime: nivel.is_some(), sale: vec![0; TROZO] })
    }

    /// Pasa `entra` y escribe lo que sale. Devuelve true cuando el flujo terminó; `fin`: ya no entra más.
    fn pasa(&mut self, entra: &[u8], fin: bool, a: &mut dyn Write) -> io::Result<bool> {
        let mut trozos = entra.chunks(TROZO).peekable();
        loop {
            let t = trozos.next().unwrap_or(&[]);
            let ultimo = trozos.peek().is_none();
            self.s.next_in = t.as_ptr(); self.s.avail_in = t.len() as c_uint;
            loop {
                self.s.next_out = self.sale.as_mut_ptr(); self.s.avail_out = TROZO as c_uint;
                let flush = if fin && ultimo { 4 } else { 0 };
                // SAFETY: next_in/avail_in y next_out/avail_out describen `t` y `sale`, vivos durante la llamada.
                let r = unsafe { if self.comprime { z_deflate(&mut *self.s, flush) } else { z_inflate(&mut *self.s, 0) } };
                let n = TROZO - self.s.avail_out as usize;
                a.write_all(&self.sale[..n])?;
                match r {
                    FIN => return if self.s.avail_in == 0 && ultimo { Ok(true) } else { Err(mal("sobran datos")) },
                    0 | -5 => if self.s.avail_out != 0 { break }, // -5: por ahora no hay más que hacer
                    _ => return Err(mal("deflate dañado")),
                }
            }
            if ultimo { return Ok(false) }
        }
    }
}
impl Drop for Z {
    // SAFETY: el flujo se abrió con el Init que toca y se cierra una sola vez.
    fn drop(&mut self) { unsafe { if self.comprime { z_deflateEnd(&mut *self.s) } else { z_inflateEnd(&mut *self.s) }; } }
}

/// Comprime a trozos con el nivel dado, como las herramientas de Android.
pub struct Comprime(Z);
impl Comprime {
    pub fn new(nivel: u8) -> io::Result<Self> { Z::new(Some(nivel)).map(Comprime) }
    pub fn mete(&mut self, d: &[u8], a: &mut dyn Write) -> io::Result<()> { if !d.is_empty() { self.0.pasa(d, false, a)?; } Ok(()) }
    pub fn acaba(mut self, a: &mut dyn Write) -> io::Result<()> { if self.0.pasa(&[], true, a)? { Ok(()) } else { Err(mal("sin terminar")) } }
}

/// Descomprime a trozos; `mete` dice si ya terminó.
pub struct Descomprime(Z);
impl Descomprime {
    pub fn new() -> io::Result<Self> { Z::new(None).map(Descomprime) }
    pub fn mete(&mut self, d: &[u8], a: &mut dyn Write) -> io::Result<bool> { self.0.pasa(d, false, a) }
}
