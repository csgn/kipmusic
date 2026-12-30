# Figure

The runner as a 3D model for [Filament](https://github.com/google/filament) 1.82.0. The app shows it while something moves. Small and still pictures, and phones on which the engine cannot run, are painted by `core/.../figure/Painter.kt` from the same file.

| File | Content |
|---|---|
| `shapes.h` | Shapes of the head, hats, headphones, hands and shoes as distance fields |
| `model.h` | The parts that can be worn, and how each one follows the bones |
| `mesh.cpp` | Turns the parts into triangles: `mesh figure.bin` |
| `figure.mat`, `ground.mat`, `contact.mat` | Light, cast shadow and the soft shadow under the feet, compiled with `matc` |
| `show.cpp` | Draws a pose with the engine, without a window |

Build with clang and libc++, and link the libraries of the Filament release for Linux.

The result goes to `app/src/main/assets/scene/`: `figure.bin` as it is, the materials compiled for phones:

```
matc -p mobile -a opengl -o figure.filamat figure.mat
```

The bones, poses, colours and cameras are in `core/src/main/kotlin/dev/kipmusic/core/figure`. A new version of the engine needs its own `matc`, the materials of another version do not load.
