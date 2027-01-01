# clij2-fft: Fast OpenCL GPU FFT based image processing algorithms for Java, Python and C++

[![Build Status](https://github.com/clij/clij2-fft/actions/workflows/build-and-deploy.yml/badge.svg)](https://github.com/clij/clij2-fft/actions/workflows/build-and-deploy.yml)
[![Build Status](https://github.com/clij/clij2-fft/actions/workflows/build.yml/badge.svg)](https://github.com/clij/clij2-fft/actions/workflows/build.yml)
[![Maven Scijava Version](https://img.shields.io/github/v/tag/clij/clij2-fft?label=Version-[Maven%20Scijava])](https://maven.scijava.org/#browse/browse:releases:net%2Fhaesleinhuepf%2Fclij2-fft_)

The clij2-fft project provides fast, easy-to-use 2D/3D FFT and FFT-based algorithms that work from Java, Python, and C++, so the same code can power plugins (e.g., convolution, deconvolution) across platforms.

There are many GPU deconvolution projects in Python, which are probably easier to use for Python programmers. clij2-fft is available in Python but is also designed so the same code can be called from Java (or from C++). Thus, the build process is a bit more complex than for Python-only implementations.

Currently, most of the focus has been on an implementation of Richardson-Lucy Deconvolution that includes non-circulant edge handling and total variation regularization. We found this particularly useful in deconvolving images from instruments with extended PSFs, for which the classic version of Richardson-Lucy sometimes produces ringing at high iteration numbers. See an example [here](https://forum.image.sc/t/deconvolution-minimizing-edge-artifacts/69828/2). [This page](./docs/deconvolution/RichardsonLucy.md) describes the algorithm, its regularization and its acceleration option.

Latest features and updates are tracked in the [Release Log](https://clij.github.io/clij2-fft/docs/releaselog). The code is still in beta; if you are experimenting with it, please submit an issue or ask on the [Image.sc Forum](https://forum.image.sc/).

The clij2-fft project is built upon [clFFT](https://github.com/arrayfire/clFFT).

## Fiji

To install clij2-fft deconvolution in Fiji and try it on a test image, follow [these instructions](./docs/fiji/test_installation.md). The options are described on the [CLIJ 3D Deconvolution GUI](./docs/fiji/deconvolution-gui.md) page.

## Python

The Python version is on [PyPI](https://pypi.org/project/clij2-fft/) (`pip install clij2-fft`); its code is in the `python` sub-directory. See [these installation instructions](./docs/python/clij-fft-python.md). This [Python example](./python/interactive%20tests/test_richardson_lucy.py) shows basic use, and this [Dask example](./python/interactive%20tests/test_richardson_lucy_dask.py) shows how to deconvolve large images in chunks.

Please note that thus far, only a small subset of potential algorithms have been implemented. For example, deconvolution is implemented for 3D images but not 2D. If you are in need of a particular FFT flavor or FFT-based algorithm, please ask questions on the forum. We can prioritize future work based on that feedback and also help others implement additional algorithms.

## Java and ImageJ

clij2-fft requires [clij2](https://clij.github.io) and clij update sites. Follow [these instructions](https://clij.github.io/clij2-docs/installationInFiji) to install clij2. You will also need to add the `clijx-deconvolution` update site.

You can then run Richardson-Lucy deconvolution from `Plugins > CLIJ > Deconvolution > CLIJ 3D Deconvolution (GUI)`; see the [GUI page](./docs/fiji/deconvolution-gui.md). It can also be run from the CLIJ2-assistant, as shown in [this video](./docs/deconvolution/clij-decon.mp4).

To build the code, follow [these instructions](./docs/buildlibs/build.md).

Currently, clij2-fft is a work in progress. The best way to learn how to use clij2-fft is to study the examples and then follow up with questions on the [Image.sc Forum](https://forum.image.sc/).

If you are a Java programmer, the clij2-fft test [here](./src/test/java/net/haesleinhuepf/clijx/tests) may be helpful.

If you are a script programmer, these [scripting examples](./src/main/jython) may be helpful.
