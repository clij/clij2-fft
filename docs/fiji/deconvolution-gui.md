# CLIJ 3D Deconvolution GUI

To start the plugin from Fiji, go to: `Plugins > CLIJ > Deconvolution > CLIJ 3D Deconvolution (GUI)`

You should see the CLIJ 3D Deconvolution GUI appear as shown below.

![The GUI](images/gui_measured.png)

## Input, iterations and regularization

Set the input image you want to deconvolve, the number of iterations, and the regularization factor.

The default value for iterations is 100. You can set it as high as 500 for very sharp deconvolution, but more iterations also amplify noise.

The regularization factor (total variation) holds back noise. 0 turns it off, 0.0002 is a good start, and higher values suppress more noise but also smooth fine detail.

If the Accelerate option is checked you can use far fewer iterations, often 25% of the number.

Each channel of a multichannel image is deconvolved separately, and each PSF option below takes a setting per channel.

## PSF

### Measured

Use this option if you have a high quality image of a single isolated bead.

Note the bead image should be taken under the same conditions as the image (same instrument, wavelength, and spacings). For a multichannel image, choose a PSF for each channel.

TODO: In the future we will read the metadata of the image and PSF and automatically rescale the PSF to the image spacings.

### Gibson-Lanni

![Gibson-Lanni tab](images/gui_gibson_lanni.png)

This is a theoretical PSF model. Fill in the spacings and optical parameters with the values the image was acquired with. Each channel has its own wavelength.

TODO: In the future we will automatically populate the theoretical PSF parameters from the metadata of the image.

### Gaussian

![Gaussian tab](images/gui_gaussian.png)

This option can be useful for some confocal, spinning disk, or light sheet systems where the PSF is approximately Gaussian. Tune the sigmas (in pixels, in XY and Z) so the Gaussian blur matches what you see in the image.

### From beads

![From beads tab](images/gui_from_beads.png)

This option extracts a PSF from multiple beads. Use this option if you have acquired an image with many beads but have not yet isolated or averaged them. Run extracts the PSF from the bead image and uses it; Extract PSF extracts it on its own, so you can check it first.

Note the bead image should be taken under the same conditions as the image (same instrument, wavelength, and spacings).

TODO: In the future we will read the metadata of the image and PSF and automatically rescale the PSF to the image spacings.

## Cells, device and GPU memory

Cell size is automatically calculated using available GPU memory. Very large images will be processed cell by cell on the GPU. GPU memory to use can be adjusted; it defaults to 80% of the GPU, and you can lower it to leave room for other programs. To set the cell size yourself, check Set cell size manually.

Device: Auto picks the best GPU (a discrete one first, then the one with the most memory). With several identical GPUs, the cells are processed on them in parallel.

## Accelerate (Biggs-Andrews)

See [Richardson-Lucy deconvolution](../deconvolution/RichardsonLucy.md).

The Accelerate option takes a larger step at each iteration. Often high quality results can be obtained in 25% of the iterations classical RL needs. It also reaches the point where noise is amplified sooner, so lower the iterations rather than keeping the same number. It uses 3 more image-sized buffers on the GPU, so cells may be smaller.

## The log

![The GUI after a run](images/gui_after_run.png)

The log shows the input image, the device, and the cell plan, and for each run the PSF, the settings, and the time it took. If something goes wrong, the log says why.

## Result

After deconvolution is finished, the result will be opened in a Fiji image window.

![Bars, XY slice: input and deconvolved](images/bars_input_vs_deconvolved_xy.png)

![Bars, YZ slice through the six hollow bars: input and deconvolved](images/bars_input_vs_deconvolved_yz.png)
