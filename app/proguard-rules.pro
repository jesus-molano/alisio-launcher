# Reglas propias de R8 para la release.

# ML Kit GenAI (Gemini Nano). ML Kit arma sus piezas al arrancar con registradores de componentes que
# encuentra por reflexión (meta-data del manifiesto) y las pide luego por clase
# (com.google.mlkit.common.sdkinternal.LazyInstanceMap). Con R8 quitando o renombrando esas clases,
# Generation.getClient() revienta con un NullPointerException (requireNonNull en el código interno de
# mlkit_genai_prompt) y el teléfono parece no admitir Nano. Visto en el S26 con la 0.10.0: en debug,
# sin R8, el mismo código ve el modelo.
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.internal.mlkit_** { *; }
-keep class * implements com.google.firebase.components.ComponentRegistrar { *; }
-keep class com.google.firebase.components.** { *; }
