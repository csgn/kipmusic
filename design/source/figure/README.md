# Figure

The runner as a 3D model for [Filament](https://github.com/google/filament) 1.82.0. The app does not use it yet.

| File | Content |
|---|---|
| `shapes.h` | Shapes of the head, hats, headphones, hands and shoes as distance fields |
| `model.h` | The parts that can be worn, and how each one follows the bones |
| `mesh.cpp` | Turns the parts into triangles: `mesh figure.bin` |
| `figure.mat`, `ground.mat`, `contact.mat` | Light, cast shadow and the soft shadow under the feet, compiled with `matc` |
| `show.cpp` | Draws a pose with the engine, without a window |

Build with clang and libc++, and link the libraries of the Filament release for Linux.
