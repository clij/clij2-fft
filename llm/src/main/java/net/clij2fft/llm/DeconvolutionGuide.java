package net.clij2fft.llm;

import org.scijava.plugin.Plugin;

import sc.fiji.llm.guidance.AbstractAgentGuide;
import sc.fiji.llm.guidance.AgentGuide;
import sc.fiji.llm.guidance.AgentGuideMetadata;

/** How to deconvolve with the CLIJ 3D Deconvolution window through the fiji_clij2fft tools. */
@Plugin(type = AgentGuide.class)
public class DeconvolutionGuide extends AbstractAgentGuide {

	public DeconvolutionGuide() {
		super(DeconvolutionToolPlugin.GUIDE, "Deconvolution with CLIJ2-FFT",
			"Deconvolve 3D images on the GPU with the CLIJ 3D Deconvolution window: the workflow, choosing and checking "
				+ "a PSF (measured, Gibson-Lanni, Gaussian, from beads), iterations, GPU memory, and many runs.",
			AgentGuide.topics(AgentGuide.Topic.IMAGE_ANALYSIS, AgentGuide.Topic.PLUGINS, AgentGuide.Topic.WORKFLOWS),
			AgentGuideMetadata.Authority.PROJECT_AUTHORED);
	}

	@Override
	public String content() {
		return """
			# Deconvolution with CLIJ2-FFT

			The CLIJ 3D Deconvolution window (Plugins > CLIJ > Deconvolution > CLIJ 3D Deconvolution (GUI)) runs
			Richardson-Lucy deconvolution, optionally with total variation regularization, on the GPU through OpenCL.
			The `fiji_clij2fft_*` tools drive that window as a person would, so the user sees every change.

			## Workflow

			1. `fiji_clij2fft_open` opens the window and returns every setting with what it means.
			2. `fiji_clij2fft_settings_set` sets `input`, the PSF (see below), `iterations` and `regularization`.
			   Check `errors` and `warnings` in the result.
			3. For a computed PSF, `fiji_clij2fft_psf_preview` makes it without deconvolving. Look at it
			   (`fiji_image_view`) before a long run.
			4. `fiji_clij2fft_run` presses Run. A large volume takes minutes: follow it with
			   `fiji_clij2fft_run_status` until `status` is `finished` or `stopped`.
			5. The result opens as `Deconvolved <input title>`: 32-bit, with the input's calibration and channel
			   colors. `stopped` means there is no result; the `warnings` say why.

			A run on a large image keeps the GPU busy for minutes. Confirm the settings with the user first, and once
			the log shows the cells and iterations, tell them roughly how long it will take.

			## Images and channels

			- The input is a 3D stack, with or without channels. Only the first time point is deconvolved.
			- Each channel is deconvolved on its own, with its own PSF. The per-channel settings (`psf_images`,
			  `bead_images`, `wavelengths_um`, `sigma_xy`, `sigma_z`) take a list with one value per channel, or one
			  value for every channel. The number of per-channel fields follows `input`, so set `input` first.
			- Images are chosen by their exact window title.

			## Choosing the PSF (`psf_type`)

			The PSF must have the same voxel size as the input; nothing is resampled. When `input` is set, the log
			reports its voxel size (for example `voxel 0.1450 x 0.1450 x 0.2000 micron`).

			### Measured
			A PSF image (`psf_images`): an averaged bead image, or one made elsewhere. Best when it was taken on the
			same microscope with the same settings. A PSF image with several channels gives its channel c to input
			channel c.

			### Gibson-Lanni
			A theoretical widefield PSF computed from the optics, for when there is no measured PSF. For light-sheet
			data prefer a measured or bead PSF, or a Gaussian.
			- `xy_spacing_um`, `z_spacing_um`: set them to the input's voxel size. They are not read from the image.
			- `wavelengths_um`: emission wavelength per channel in μm (about 0.51 for GFP, 0.61 for mCherry).
			- `numerical_aperture`: of the objective.
			- `ri_immersion`: oil 1.515, glycerol 1.47, silicone 1.40, water 1.33, air 1.0.
			- `ri_sample`: about 1.33 to 1.38 for live cells; mounting media up to about 1.52.
			- `psf_depth_um`: depth of the imaged plane below the coverslip. When `ri_sample` differs from
			  `ri_immersion`, a larger depth adds the axial asymmetry of spherical aberration.
			- `psf_xy_size`, `psf_z_size`: PSF size in pixels. It must hold the PSF's spread, above all in Z at low NA;
			  a bigger PSF costs GPU memory and time.
			- `confocal_factor`: 1 for widefield. A value strictly between 1 and 2 squares the PSF, an approximation
			  for confocal and spinning disk.

			### Gaussian
			A Gaussian with `sigma_xy` and `sigma_z` in pixels, per channel: a quick approximation. For widefield,
			sigma is about 0.21·λ/NA laterally and 0.66·λ·n/NA² axially, in μm (λ the emission wavelength, n the
			immersion refractive index); divide by the voxel size for pixels. FWHM = 2.355 × sigma.

			### From beads
			Extracts the PSF from an image of sub-resolution beads (`bead_images`) taken with the same optics and voxel
			size as the input. The beads are found with an Otsu threshold, and the PSF is computed by deconvolving the
			bead image with points at the bead centers. The beads should be isolated and well above background.
			- The preview opens `Thresholded Beads` (check that each bead is one object) and `Extracted PSF`.
			- The extracted PSF is as big as the bead image, so crop the bead image to the region around the beads.
			- Run extracts the PSF again. Its size is only known then, so the automatic cells can't plan for it and
			  the volume runs in one piece unless `manual_cells` is true.

			## Iterations and regularization

			- `iterations`: more iterations sharpen further but amplify noise. 50 to 200 is common; judge the result,
			  not the number.
			- `regularization`: the total variation factor; 0 turns it off. A small value (about 0.0001 to 0.002)
			  holds back noise at high iterations; too much flattens fine structure.
			- `accelerate` (true/false): Biggs-Andrews acceleration. It reaches about the same result in far fewer
			  iterations (often 2 to 4 times fewer), so lower `iterations` when it is on; it also reaches the
			  noise-amplifying stage sooner. It needs 3 more image-sized GPU buffers, so cells may be smaller.

			## GPU, memory and cells

			- `device`: `Auto: <GPU>` or a device from the window's list. Several identical GPUs work in parallel on
			  cells.
			- A volume too big for the GPU is split into cells. `gpu_memory_gb` caps the automatic plan, and `cells`
			  (read only) says how many cells Run will use. `manual_cells` with `cell_size` (x, y, z in pixels)
			  overrides the plan.
			- An OpenCL error, for example -1001 (no platform), means the GPU driver can't be reached. The log says so.
			  Don't retry in a loop; tell the user.

			## Many runs

			- Runs go one at a time. Wait for `finished` or `stopped` before changing settings or pressing Run again.
			- Every result is titled `Deconvolved <input title>`. Rename each one when it finishes, with the settings in
			  the title, using the `result_image` id from the run status (for example `selectImage(id); rename("...");`
			  through `fiji_macro_run`).
			- Every run also opens the PSF images it computed. Close those you don't need.
			- Each result is a 32-bit copy of the input, so many results use a lot of memory. Close the ones you have
			  compared.
			- For a sweep, change one setting at a time (for example iterations 50, 100, 200) and compare the same
			  region of each result.

			## Without the window

			For batch work, a script can run the command `CLIJ 3D Deconvolution (no GUI)` (Plugins > CLIJ >
			Deconvolution) through `CommandService`. Its parameters are `input`, `psfType` (`Measured`,
			`Gibson-Lanni` or `Gaussian`), `psf`, `wavelength`, `xySpacing`, `zSpacing`, `numericalAperture`,
			`riImmersion`, `riSample`, `psfDepth`, `psfXYSize`, `psfZSize`, `confocalFactor`, `sigmaXY`, `sigmaZ`,
			`iterations`, `regularization`, `accelerate`, `device`, `gpuMemoryGB` and `cellSize`. The per-channel ones are text
			such as `"0.51,0.61"`. It returns the result as `output` without showing it, and it can't extract a PSF
			from beads.
			""";
	}
}
