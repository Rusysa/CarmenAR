# Reglas de ofuscacion para CarmenAR.
# SceneView, Filament y ARCore publican sus propias reglas de consumidor.

# Modelos de datos leidos por nombre desde JSON (no usan reflexion, pero se protegen
# por si en el futuro se migra a una libreria de serializacion).
-keep class mx.unacar.carmenaar.data.** { *; }

# Kotlin metadata necesaria para las API inline de SceneView.
-keepattributes RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations,AnnotationDefault

# Suprime avisos de dependencias que no usamos
-dontwarn org.jetbrains.annotations.**
