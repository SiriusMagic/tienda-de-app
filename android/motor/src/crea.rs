//! Hacer un parche (solo en el ordenador): bsdiff sobre los dos APK sin comprimir.

use std::fs::File;
use std::io::{self, Read, Write};

use lzma_rust2::{LzmaOptions, LzmaWriter};

use crate::{apk, mal, zlib::Comprime, ABIERTO, DICCIONARIO, MARCA};

fn lee(f: &File, e: &apk::Entrada) -> io::Result<Vec<u8>> { let mut v = Vec::new(); apk::descomprime(f, e, &mut v)?; Ok(v) }

/// El nivel que vuelve a dar los mismos bytes, o nada: esa entrada se queda comprimida en el parche.
fn nivel(suelto: &[u8], comprimido: &[u8]) -> io::Result<Option<u8>> {
    for n in [9, 6, 1, 5, 8, 7, 4, 3, 2] {
        let mut v = Vec::new(); let mut z = Comprime::new(n)?; z.mete(suelto, &mut v)?; z.acaba(&mut v)?;
        if v == comprimido { return Ok(Some(n)) }
    }
    Ok(None)
}

fn aprieta(d: &[u8]) -> io::Result<Vec<u8>> {
    let mut o = LzmaOptions::with_preset(9); o.dict_size = DICCIONARIO;
    let mut w = LzmaWriter::new_use_header(Vec::new(), &o, Some(d.len() as u64))?; w.write_all(d)?; Ok(w.finish()?)
}

pub fn parche(viejo: &File, nuevo: &File) -> io::Result<Vec<u8>> {
    let mut a = Vec::new(); apk::abierto(viejo, &apk::entradas(viejo)?, &mut a)?;
    let mut ordenes = Vec::new(); let mut es = Vec::new();
    for e in apk::entradas(nuevo)? {
        let mut c = Vec::new(); apk::copia(nuevo, e.desde, e.ocupa, &mut c)?;
        if e.mide > 0 { if let Some(n) = nivel(&lee(nuevo, &e)?, &c)? { es.push((e, n)); } }
    }
    let mut p = 0;
    ordenes.extend((es.len() as u64).to_le_bytes());
    for (e, n) in &es { for x in [e.desde - p, e.mide, *n as u64] { ordenes.extend(x.to_le_bytes()); } p = e.desde + e.ocupa; }
    let mut b = Vec::new(); apk::abierto(nuevo, &es.into_iter().map(|e| e.0).collect::<Vec<_>>(), &mut b)?;
    if a.len() as u64 > ABIERTO || b.len() as u64 > ABIERTO { return Err(mal("demasiado grande")) }

    let mut bs = Vec::new(); qbsdiff::Bsdiff::new(&a, &b).compare(io::Cursor::new(&mut bs))?;
    let n = |o: usize| i64::from_le_bytes(bs[o..o + 8].try_into().unwrap()) as usize; // «BSDIFF40» y tres largos
    let (c, d) = (32 + n(8), 32 + n(8) + n(16));
    let abre = |d: &[u8]| { let mut v = Vec::new(); bzip2::read::BzDecoder::new(d).read_to_end(&mut v).map(|_| v) };
    let (cuentas, difs, mas) = (abre(&bs[32..c])?, abre(&bs[c..d])?, abre(&bs[d..])?);
    ordenes.extend((b.len() as u64).to_le_bytes());
    let mut tramos: Vec<[u64; 3]> = Vec::new(); let mut empieza = 0i64;
    for t in cuentas.chunks_exact(24) {
        let x = |i: usize| u64::from_le_bytes(t[i * 8..i * 8 + 8].try_into().unwrap());
        // bsdiff guarda el signo aparte.
        let salta = if x(2) >> 63 == 1 { -((x(2) & !(1 << 63)) as i64) } else { x(2) as i64 };
        if x(0) + x(1) > 0 { tramos.push([x(0), x(1), salta as u64]); }
        else if let Some(t) = tramos.last_mut() { t[2] = (t[2] as i64 + salta) as u64; } else { empieza += salta; } // un salto suelto
    }
    ordenes.extend(empieza.to_le_bytes());
    for y in tramos.into_iter().flatten() { ordenes.extend(y.to_le_bytes()); }
    let flujos = [aprieta(&ordenes)?, aprieta(&difs)?, aprieta(&mas)?];
    let mut s = MARCA.to_vec();
    for f in &flujos { s.extend((f.len() as u32).to_le_bytes()); }
    for f in flujos { s.extend(f); }
    Ok(s)
}
