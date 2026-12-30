# Richardson-Lucy Deconvolution

[Richardson-Lucy](https://en.wikipedia.org/wiki/Richardson%E2%80%93Lucy_deconvolution) is an iterative deconvolution algorithm that can be used to reconstruct a blurred image.

## Richardson-Lucy with Total Variation Regularization
To prevent noise amplification the Richardson-Lucy algorithm should be regularized. Richardson-Lucy with Total Variation Regularization is described [here](https://pubmed.ncbi.nlm.nih.gov/16586486/).

## Acceleration (Biggs-Andrews)
Accelerated Richardson-Lucy reaches about the same result as plain Richardson-Lucy in far fewer iterations. Each iteration first extrapolates along the last step, by an amount set by how well the last two steps agree, then does an ordinary Richardson-Lucy update from there ([Biggs and Andrews, 1997](https://doi.org/10.1364/AO.36.001766)).

- **Iterations:** use about a quarter to a fifth of the plain number. On our test images, 22 accelerated iterations matched 100 plain ones, and 40 matched 250; the ratio grows with the number of iterations.
- **Noise:** acceleration also reaches the stage where noise is amplified sooner, so lower the number of iterations when it is on rather than keeping the same number.
- **Speed and memory:** each iteration costs a little more (about 25% in our tests), so a run is about 2 to 3 times faster overall. It needs 3 more image-sized buffers on the GPU, so large images may be split into smaller cells.
- **Turning it on:** in Fiji, tick `Accelerate (Biggs-Andrews)` in the deconvolution GUI, or set `accelerate` in the no-GUI command. In Python (version 0.32 and later), pass `accelerate=True` to `richardson_lucy`, `richardson_lucy_nc` or `richardson_lucy_dask`.
