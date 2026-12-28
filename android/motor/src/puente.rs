//! La única puerta para Kotlin (`data/Motor.kt`). Un fallo es un texto, nunca un cierre de la app.

use std::panic::{catch_unwind, AssertUnwindSafe};
use std::path::PathBuf;

use jni::objects::{JByteArray, JClass};
use jni::sys::{jbyteArray, jlong};
use jni::JNIEnv;

/// null si salió bien; si no, por qué no.
#[no_mangle]
pub extern "system" fn Java_com_zirakusa_tienda_data_Motor_aplica(env: JNIEnv, _: JClass, viejo: JByteArray, parche: JByteArray, suelto: JByteArray, nuevo: JByteArray, tope: jlong) -> jbyteArray {
    let r = catch_unwind(AssertUnwindSafe(|| {
        let ruta = |b: &JByteArray| env.convert_byte_array(b).map(|b| PathBuf::from(String::from_utf8_lossy(&b).into_owned())).unwrap_or_default();
        crate::aplica(&ruta(&viejo), &ruta(&parche), &ruta(&suelto), &ruta(&nuevo), tope.max(0) as u64).map_err(|e| e.to_string())
    })).unwrap_or_else(|_| Err("dañado".into()));
    match r { Ok(()) => std::ptr::null_mut(), Err(e) => env.byte_array_from_slice(e.as_bytes()).map(|b| b.into_raw()).unwrap_or(std::ptr::null_mut()) }
}
