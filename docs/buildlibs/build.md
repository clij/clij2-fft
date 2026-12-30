# Building the code

## Overview
The C++ library **clij2fft** implements several FFT-based algorithms built on top of [clFFT](https://github.com/clMathLibraries/clFFT). This library is independent of Java.

**Note:** For Java, native libraries are now included in the JAR, so there is no need to manually copy them to an update site or Fiji installation.

---

## Building Native Libraries

### **Using GitHub Actions (Recommended)**
- **No local native builds are required or recommended.**
- If you modify the native code, push your changes to GitHub with the commit message containing `[build natives]`.
- GitHub Actions will build the native libraries for all platforms and commit the updated libraries back to the repo.
- Pull the latest changes to get the updated native libraries.

## Java release cycle

### Building the Java Plugin

If you modified the native code, **build the new natives following the new workflow**. Then run the following Maven command to build the jar:
   ```sh
   mvn clean package "-Dgpg.skip=true" "-Djavacpp.skip=true"
   ```

### Installation of the Java plugin in your local Fiji

Once the Java plugin is built, copy the JAR (`./target/clij2-fft_-{version}.jar`) to your Fiji installation (`Fiji.app/plugins/`), replacing any older clij2-fft jar there.

### Java releases to scijava maven
To create a release:
1. Ensure all native libraries are up-to-date (built via GitHub Actions).
2. Use the `release-version.sh` script from [scijava-scripts](https://github.com/scijava/scijava-scripts) with the following arguments to skip native builds and GPG signing:
   ```sh
   ./release-version.sh -Darguments="-Dgpg.skip=true -Djavacpp.skip=true"
   ```

## Python releases to PyPI
Run [`python/release.sh <version>`](../../python/release.sh). It copies CI's native libraries into `python/lib`, stops if they are older than the native code, sets the version, runs the tests, builds the wheel and checks it. It prints the remaining steps: upload with twine, commit and push.

## Troubleshooting
- Search the [Image.sc Forum](https://forum.image.sc/search?q=clij2-fft) for more information.
- Ask questions on the forum if previous discussions are unclear.

---
<details>
<summary>Building Native Libraries Locally - Legacy (Click to expand)</summary>
## Building Native Libraries - Legacy

### **Old Workflow (Local Builds)**
If you still need to build natives locally (e.g., for testing or development), follow the instructions below.

#### **Prerequisites for All Operating Systems**
- [clFFT](https://github.com/clMathLibraries/clFFT/releases)

---

#### **Windows**

##### **Prerequisites**
- [Visual Studio Community C++ Compiler](https://visualstudio.microsoft.com/vs/community/)
- [Git for Windows with Bash Terminal](https://gitforwindows.org/)
- [OpenCL headers](https://github.com/KhronosGroup/OpenCL-Headers)
   (copy the ```CL``` directory to c:/OpenCL/include)
- OpenCL library (OpenCL.lib)
   Option 1: If Cuda installed copy from ```C:\Program Files\NVIDIA GPU Computing Toolkit\CUDA\vxx.x\lib\x64```
   Option 2: build from source

##### **Build Instructions**
1. From the Start menu, run **'x64 Native Tools Command Prompt for VS'**.
2. From the Command Prompt, start a bash shell: `"C:\Program Files\Git\bin\sh.exe"`.
3. Run [`cppbuild.sh`](../../native/cppbuild.sh) from the `native` folder: `cd native && ./cppbuild.sh` (it looks for the `clij2fft` project in the current folder; run from elsewhere it prints `Warning: Project "clij2fft" not found` and builds nothing).
4. If step 3 fails, check [`./native/clij2fft/cppbuild.sh`](../../native/clij2fft/cppbuild.sh) and verify that OpenCL and clFFT are installed in the correct locations.
5. The updated library (`clij2fft.dll`) and dependencies will be in the `./lib/windows-x86_64/` directory.

#### **Linux**
##### **Prerequisites**
- [gcc](https://gcc.gnu.org/)

##### **Build Instructions**
1. From a bash terminal, run [`cppbuild.sh`](../../native/cppbuild.sh) from the `native` folder: `cd native && ./cppbuild.sh` (it looks for the `clij2fft` project in the current folder; run from elsewhere it prints `Warning: Project "clij2fft" not found` and builds nothing).
2. If step 1 fails, check [`./native/clij2fft/cppbuild.sh`](../../native/clij2fft/cppbuild.sh) and verify that OpenCL and clFFT are installed in the correct locations.
3. The updated library (`libclij2fft.so`) and dependencies will be in the `./lib/linux-x86_64/` directory.

#### **macOS (Intel and Apple Silicon M1/M2/M3)**
##### **Prerequisites**
- `clFFT` needs to be built from source
  ```sh
   brew install cmake || true
   git clone https://github.com/clMathLibraries/clFFT.git
   cd clFFT/src
   sed -i.bak 's/cmake_minimum_required( VERSION 3.1 )/cmake_minimum_required( VERSION 3.6 )/' CMakeLists.txt
   mkdir build && cd build
   cmake .. -DCMAKE_BUILD_TYPE=Release -DBUILD_SHARED_LIBS=ON -DCMAKE_INSTALL_PREFIX=/usr/local   # /opt/homebrew on Apple Silicon
   make -j$(sysctl -n hw.ncpu) && sudo make install
  ```

##### **Build Instructions**
1. From a bash terminal, run [`cppbuild.sh`](../../native/cppbuild.sh) from the `native` folder: `cd native && ./cppbuild.sh` (it looks for the `clij2fft` project in the current folder; run from elsewhere it prints `Warning: Project "clij2fft" not found` and builds nothing).
2. If step 1 fails, check [`./native/clij2fft/cppbuild.sh`](../../native/clij2fft/cppbuild.sh) and verify that OpenCL and clFFT are installed in the correct locations.
3. For macOS, the native library `libclij2fft` needs to be modified with `install_name_tool` to find `clFFT` in its current directory:
   ```sh
   install_name_tool -change libclFFT.2.dylib @rpath/libclFFT.2.dylib ../../../lib/macosx-arm64/libclij2fft.dylib
   ```
4. The universal macOS libraries used by the Python package (`lib/macosx-universal2`) are made by CI. To make them by hand from both builds:
   ```sh
   lipo -create -output lib/macosx-universal2/libclij2fft.dylib lib/macosx-x86_64/libclij2fft.dylib lib/macosx-arm64/libclij2fft.dylib
   lipo -create -output lib/macosx-universal2/libclFFT.2.dylib lib/macosx-x86_64/libclFFT.2.dylib lib/macosx-arm64/libclFFT.2.dylib
   ```
5. The updated library (`libclij2fft.dylib`) and dependencies will be in the `./lib/macosx-x86_64/` or `./lib/macosx-arm64/` directory.

</details>
