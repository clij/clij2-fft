# Release Log

CLIJ2-FFT is still in beta so the release process is somewhat informal.    

The release log is updated when major changes are merged to github.  The changes may take a couple of weeks to get on the Fiji update site depending on the release schedule of Clij2.  If you would like to test the newest changes post a request on the [Image.sc Forum](https://forum.image.sc/).  

There is both a python version and a java version and the exact set of features may be different between the two (for example in the java version we do not have access to dask).

# Python

## 0.32 (2026-12-31)

1.  Biggs-Andrews acceleration: `accelerate=True` on `richardson_lucy`, `richardson_lucy_nc` and `richardson_lucy_dask`. It reaches about the same result as plain Richardson-Lucy in a quarter to a fifth of the iterations (on test images, 22 accelerated iterations matched 100 plain ones), for 3 more image-sized GPU buffers. It also reaches the stage where noise is amplified sooner, so lower the number of iterations when it is on.
2.  Fixed: `richardson_lucy` ignored `first_guess` (it started from ones); it now starts from `first_guess` when one is given.

## 0.31 (2026-12-07)

1.  Up-to-date native libraries for all platforms; 0.29 and 0.30 had shipped 2024 Linux and macOS libraries. The macOS library is universal (Intel and Apple Silicon).
2.  Errors from the GPU code raise exceptions, with clFFT's error names, instead of passing silently (before, a missing GPU driver gave a flat or unchanged image).
3.  One OpenCL context per device is reused instead of one per call. This fixes GPU memory growing with every call when `lib` is passed.
4.  Images are padded to sizes from a table of FFT sizes.
5.  Fixed: images with more than 2^24 voxels.

## 0.30 (2026-01-27)

1.  Updated Windows library.
2.  `richardson_lucy_dask`: fixes for empty chunks and for the output type.

## 0.29 (2025-07-24)

1.  Fixed: padding of zero-length axes.

## 0.28 (2024-12-04)

1.  `richardson_lucy_dask`: a larger safety factor in its GPU memory estimate.

## 0.27 (2024-08-25)

1.  `richardson_lucy_dask` can use several GPUs (`num_devices`), and the functions take `platform` and `device` to choose the GPU.

## 0.24 - 0.26 (2023-10-24 to 2023-12-11)

1.  Add ```richardson_lucy_dask``` (0.24).
2.  pyopencl is a dependency; scripts to list the OpenCL platforms and devices (`print_info`) and to test the installation.

## 0.23 and earlier

Implementation of python wrappers to the RL algorithm with non-circulant edge handling and total variation noise regularization.

# Java

## 2.2.0.23 (in development; builds are uploaded to the clijx-deconvolution update site)

1.  Biggs-Andrews acceleration: an `Accelerate (Biggs-Andrews)` option in the GUI, the no-GUI command and cell mode (see the Python 0.32 entry).
2.  The GUI log gives each run's settings and its total time.
3.  `Plugins > CLIJ > Deconvolution > CLIJ 3D Deconvolution (no GUI)` runs the deconvolution from macros and scripts, and scripts can drive the GUI (settings, Run, log).
4.  Choose the OpenCL device in the GUI; with several identical GPUs, cells run on them in parallel.
5.  Automatic cells: the GUI chooses cell sizes from the GPU memory (with a GPU memory setting) and logs the plan.
6.  Multichannel images, with a PSF per channel.
7.  Images are padded to sizes from a table of FFT sizes.
8.  A failed cell stops the run and frees its GPU memory, and errors from the GPU code are reported.
9.  Fixed: images with more than 2^24 voxels.
10. Native libraries for linux-arm64.

## 2.2.0.20 - 2.2.0.22 (2025-12-03)

Release process fixes only.

## 2.2.0.19

1.  Natives for all OSes and arch are now included in the jar file.

## 2.2.0.14

1.  Total Variation regularization option added.  This option is useful when deconvolving noisy images.  
2.  Non-circulant deconvolution option added.  This option is useful when deconvolving extended objects and structure near edges.   
3.  Update some pointers from 'long' to 'long long' to address issues that could occur addressing 64 bit memory locations.  

## Pre 2.2.0.14 

Implementation of core RL algorithm within OpenCL and CLIJ framework. 