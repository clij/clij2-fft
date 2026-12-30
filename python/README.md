# clij2-fft (featuring non-circulant rltv deconvolution)

clij2-fft is a prototype implementation of a framework for OpenCL based FFT algorithms. The most used algorithm from this project is the OpenCL implementation of the non-circulant Richardson-Lucy deconvolution algorithm with total variation regularization.

Install with `pip install clij2-fft`; you need a GPU with an OpenCL driver. Documentation and examples: https://github.com/clij/clij2-fft

Non-circulant Richardson-Lucy with total variation regularization can be called as follows

```
from clij2fft.richardson_lucy import richardson_lucy_nc
decon_clij2=richardson_lucy_nc(im,psf,100,0.0002)
```

With Biggs-Andrews acceleration (version 0.32 and later), about a quarter of the iterations gives a similar result ([details](https://github.com/clij/clij2-fft/blob/master/docs/deconvolution/RichardsonLucy.md))

```
decon_clij2=richardson_lucy_nc(im,psf,25,0.0002,accelerate=True)
```

or, for large images that need to be split into chunks, with dask

```
from clij2fft.richardson_lucy_dask import richardson_lucy_dask
decon=richardson_lucy_dask(img, psf, 100, 0.0001)
```

If you need support for the library please post a question on the [Image.sc Forum](https://forum.image.sc/).

Long term we hope to integrate FFT based math more closely with the [CLIc project](https://github.com/clEsperanto/CLIc_prototype).  The goal is to make it easy to write algorithms such as convolution, correlation, registration and deconvolution that consist of a series of FFTs combined with other math operations. 
