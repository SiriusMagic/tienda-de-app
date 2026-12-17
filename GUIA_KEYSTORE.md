# 📦 Guía: Usando el Keystore Centralizado de Stone

## 🎯 Problema Resuelto

✅ **Antes:** APKs con firmas diferentes → conflictos de instalación  
✅ **Ahora:** Todos los APKs con la MISMA firma → instalación sin conflictos

## 🔄 Flujo de Trabajo

### 1. Generar APKs desde Stone

```bash
cd ../Stone/android-native

# Compilar todos los tipos
./gradlew clean

# Debug
./gradlew assembleDebug

# Release (para la tienda)
./gradlew assembleRelease

# Preview (para pruebas)
./gradlew assemblePreview

# O usar el script:
./build-signed-apk.sh all
```

### 2. Los APKs saldrán automáticamente FIRMADOS

```
app/build/outputs/apk/
├── debug/app-debug.apk          ✅ Firmado
├── release/app-release.apk      ✅ Firmado
└── preview/app-release.apk      ✅ Firmado (como preview)
```

### 3. Copiar a la Tienda

```bash
cp ../Stone/android-native/app/build/outputs/apk/release/app-release.apk \
   ./apks/stone-vX.X.X.apk

git add apks/
git commit -m "Add Stone APK vX.X.X"
git push
```

## 🔐 Keystore Centralizado

- **Ubicación:** `../Stone/android-native/keystore/debug.keystore`
- **Configuración:** `../Stone/android-native/keystore/keystore.properties`
- **Contraseña:** `android`

### ⚠️ IMPORTANTE

Todos tus 18 APKs deben ser compilados con este MISMO keystore para que:
1. Los testers puedan instalarlos sin conflictos
2. Puedas actualizarlos sin desinstalar
3. Funcione correctamente la tienda

## 📱 Para Testers

Los testers pueden:

```bash
# Descargar e instalar desde la tienda
adb install -r stone-vX.X.X.apk

# O desde la tienda gráfica:
# - App Store (tienda de apps)
# - Click en "Install"
# - Se instala/actualiza sin conflictos
```

## 🔄 Si Necesitas Actualizar el Keystore

**NO lo hagas a menos que sea absolutamente necesario.**

Si necesitas regenerarlo:

```bash
cd ../Stone/android-native
rm keystore/debug.keystore
# Regenerar...

# Luego DEBES recompilar todos los APKs de la tienda
# Si no, no instalarán correctamente
```

## ✅ Checklist para Releases

- [ ] Compilé con `./build-signed-apk.sh all`
- [ ] Los APKs están en `app/build/outputs/apk/`
- [ ] Copié el APK release a `../tienda-de-app/apks/`
- [ ] Actualicé `catalog.json` con la nueva versión
- [ ] Git: `git add`, `git commit`, `git push`
- [ ] Probé la instalación en un dispositivo
- [ ] Verificó que se actualiza sin conflictos

## 🐛 Problemas

### "signatures do not match"
→ Significa que el APK tiene OTRA firma  
→ Regenera con Stone desde cero

### APK no instala
→ Desinstala versión anterior  
→ Instala la nueva  
→ Si no funciona, verifica que sea el mismo keystore

### ¿Dónde veo el keystore usado?
```bash
cd ../Stone/android-native
keytool -list -v -keystore keystore/debug.keystore -storepass android
```

---

**Para más detalles:** Ver `../Stone/android-native/keystore/README.md`
