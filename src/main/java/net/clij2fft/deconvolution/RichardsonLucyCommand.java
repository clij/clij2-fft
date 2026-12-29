package net.clij2fft.deconvolution;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.scijava.ItemIO;
import org.scijava.command.Command;
import org.scijava.command.ContextCommand;
import org.scijava.app.StatusService;
import org.scijava.log.LogService;
import org.scijava.plugin.Parameter;
import org.scijava.plugin.Plugin;

import ij.ImagePlus;
import ij.plugin.Duplicator;
import net.clij2fft.deconvolution.RichardsonLucyModelController.PSFTypeEnum;
import net.haesleinhuepf.clij2.CLIJ2;
import net.haesleinhuepf.clijx.imglib2cache.CellPlanner;
import net.imagej.ops.OpService;
import net.imglib2.img.Img;
import net.imglib2.img.display.imagej.ImageJFunctions;

/**
 * Richardson-Lucy deconvolution without the GUI, for macros, scripts and other tools:
 * the deconvolution the GUI's Run does, with a measured PSF image or a computed PSF
 * (Gibson-Lanni or Gaussian), and cells planned from the device's memory as the GUI
 * plans them. Per-channel values are one value for every channel, or one per channel
 * separated by commas. Values are not remembered between runs: a value left out is
 * the default, so scripts get the same result every time.
 */
@Plugin(type = Command.class, headless = true, menuPath = "Plugins>CLIJ>Deconvolution>CLIJ 3D Deconvolution (no GUI)")
public class RichardsonLucyCommand extends ContextCommand {

	@Parameter
	private OpService ops;

	@Parameter
	private LogService log;

	@Parameter
	private StatusService status;

	@Parameter(label = "Input image", persist = false)
	private ImagePlus input;

	@Parameter(label = "PSF", choices = { "Measured", "Gibson-Lanni", "Gaussian" }, persist = false)
	private String psfType = "Measured";

	// not filled with the active image: a PSF left out must not silently become whatever is open
	@Parameter(label = "PSF image (measured)", required = false, autoFill = false,
		description = "One channel, used for every channel, or one channel per input channel", persist = false)
	private ImagePlus psf;

	@Parameter(label = "Wavelength (μm, Gibson-Lanni)", description = "Per channel", persist = false)
	private String wavelength = "0.5";

	@Parameter(label = "XY spacing (μm, Gibson-Lanni)", persist = false)
	private float xySpacing = 0.1f;

	@Parameter(label = "Z spacing (μm, Gibson-Lanni)", persist = false)
	private float zSpacing = 0.3f;

	@Parameter(label = "Numerical aperture (Gibson-Lanni)", persist = false)
	private float numericalAperture = 1.3f;

	@Parameter(label = "RI immersion (Gibson-Lanni)", persist = false)
	private float riImmersion = 1.5f;

	@Parameter(label = "RI sample (Gibson-Lanni)", persist = false)
	private float riSample = 1.4f;

	@Parameter(label = "PSF depth (μm, Gibson-Lanni)", persist = false)
	private float psfDepth = 0.1f;

	@Parameter(label = "PSF XY size (px, Gibson-Lanni)", persist = false)
	private int psfXYSize = 128;

	@Parameter(label = "PSF Z size (px, Gibson-Lanni)", persist = false)
	private int psfZSize = 128;

	@Parameter(label = "Confocal factor (Gibson-Lanni)", persist = false)
	private float confocalFactor = 1f;

	@Parameter(label = "Sigma XY (px, Gaussian)", description = "Per channel", persist = false)
	private String sigmaXY = "1.0";

	@Parameter(label = "Sigma Z (px, Gaussian)", description = "Per channel", persist = false)
	private String sigmaZ = "3.0";

	@Parameter(label = "Iterations", min = "1", persist = false)
	private int iterations = 100;

	@Parameter(label = "Regularization factor", description = "Total variation; 0 = off", min = "0", persist = false)
	private float regularization = 0.0002f;

	@Parameter(label = "Accelerate (Biggs-Andrews)", description = "About the same result in far fewer iterations; 3 more image-sized GPU buffers", persist = false)
	private boolean accelerate = false;

	@Parameter(label = "Device", description = "Auto, or a device as listed in the GUI's device list", persist = false)
	private String device = "Auto";

	@Parameter(label = "GPU memory to use (GB)", description = "Per device; 0 = 80% of the device", min = "0", persist = false)
	private double gpuMemoryGB = 0;

	@Parameter(label = "Cell size", description = "auto, or x,y,z in pixels", persist = false)
	private String cellSize = "auto";

	@Parameter(type = ItemIO.OUTPUT)
	private ImagePlus output;

	@Override
	public void run() {
		try {
			output = deconvolve();
		}
		catch (IllegalArgumentException | IllegalStateException e) {
			cancel(e.getMessage());
		}
	}

	private ImagePlus deconvolve() {
		if (input == null) throw new IllegalArgumentException("No input image");
		if (psfType.equals("Measured") && psf == null) throw new IllegalArgumentException("Choose a PSF image for a measured PSF");
		int nChannels = input.getNChannels();
		DeviceChoice choice = chooseDevice(device);
		log.info("Deconvolution: device " + choice.label);

		RichardsonLucyModelController model = new RichardsonLucyModelController(ops, log, status);
		List<String> warnings = new ArrayList<>();
		model.setWarningListener(warnings::add);
		model.setIterations(iterations);
		model.setRegularizaitonFactor(regularization);
		model.setAccelerate(accelerate);
		model.setXYSpacing(xySpacing);
		model.setZSpacing(zSpacing);
		model.setNA(numericalAperture);
		model.setRiImmersion(riImmersion);
		model.setRiSample(riSample);
		model.setPSFDepth(psfDepth);
		model.setPsfXYSize(psfXYSize);
		model.setPsfZSize(psfZSize);
		model.setConfocalFactor(confocalFactor);
		model.setDeviceName(choice.name);
		model.setDeviceIndices(choice.indices);

		Img[] psfs = psfs(model, nChannels);
		planCells(model, choice, psfs);

		ImagePlus out = model.deconvolve(input, psfs);
		if (out == null) {
			throw new IllegalStateException(warnings.isEmpty() ? "Deconvolution failed" : String.join("; ", warnings));
		}
		return out;
	}

	/** "Auto" (the first choice), or the choice or device with this name. */
	static DeviceChoice chooseDevice(String name) {
		List<DeviceChoice> choices;
		try {
			choices = DeviceChoice.choices(DeviceChoice.list());
		}
		catch (Exception | LinkageError e) {
			throw new IllegalStateException(RichardsonLucyModelController.describeOpenCLFailure(e));
		}
		if (choices.isEmpty()) throw new IllegalStateException("No OpenCL device found");
		String wanted = name == null ? "auto" : name.trim();
		if (wanted.isEmpty() || wanted.equalsIgnoreCase("auto")) return choices.get(0);
		for (DeviceChoice c : choices) {
			if (c.label.equalsIgnoreCase(wanted)) return c;
		}
		for (DeviceChoice c : choices.subList(1, choices.size())) {
			if (c.name.equalsIgnoreCase(wanted)) return c;
		}
		List<String> labels = new ArrayList<>();
		for (DeviceChoice c : choices) labels.add(c.label);
		throw new IllegalArgumentException("No device '" + name + "'; devices: " + String.join(", ", labels));
	}

	private Img[] psfs(RichardsonLucyModelController model, int nChannels) {
		Img[] psfs = new Img[nChannels];
		switch (psfType) {
			case "Measured":
				if (psf == null) throw new IllegalArgumentException("Choose a PSF image for a measured PSF");
				model.setPSFType(PSFTypeEnum.MEASURED_SINGLE_BEAD);
				for (int c = 0; c < nChannels; c++) {
					ImagePlus p = psf;
					if (p.getNChannels() > 1) {
						// a multichannel PSF image: its matching channel, or its last one
						int pc = Math.min(c + 1, p.getNChannels());
						p = new Duplicator().run(p, pc, pc, 1, p.getNSlices(), 1, 1);
					}
					psfs[c] = ImageJFunctions.convertFloat(p);
				}
				break;
			case "Gibson-Lanni":
				model.setPSFType(PSFTypeEnum.GIBSON_LANNI);
				float[] wavelengths = perChannel(wavelength, nChannels, "wavelength");
				for (int c = 0; c < nChannels; c++) {
					model.setWavelength(wavelengths[c]);
					psfs[c] = model.computePSF(PSFTypeEnum.GIBSON_LANNI, null);
				}
				break;
			case "Gaussian":
				model.setPSFType(PSFTypeEnum.GAUSSIAN);
				float[] sxy = perChannel(sigmaXY, nChannels, "sigma XY");
				float[] sz = perChannel(sigmaZ, nChannels, "sigma Z");
				for (int c = 0; c < nChannels; c++) {
					model.setSigmaXY(sxy[c]);
					model.setSigmaZ(sz[c]);
					psfs[c] = model.computePSF(PSFTypeEnum.GAUSSIAN, null);
				}
				break;
			default:
				throw new IllegalArgumentException("Unknown PSF '" + psfType + "'; use Measured, Gibson-Lanni or Gaussian");
		}
		return psfs;
	}

	/** Cells as the GUI plans them (or the given size), set on the model. */
	private void planCells(RichardsonLucyModelController model, DeviceChoice choice, Img[] psfs) {
		long[] volume = { input.getWidth(), input.getHeight(), input.getNSlices() };
		if (!cellSize.trim().equalsIgnoreCase("auto")) {
			float[] size = perChannel(cellSize, 3, "cell size");
			model.setUseCells(true);
			model.setXCellSize(Math.round(size[0]));
			model.setYCellSize(Math.round(size[1]));
			model.setzCellSize(Math.round(size[2]));
			log.info(String.format(Locale.ROOT, "Deconvolution: cells of %d x %d x %d (given)", Math.round(size[0]),
				Math.round(size[1]), Math.round(size[2])));
			return;
		}
		long total, maxAllocation;
		try {
			CLIJ2 clij2 = CLIJ2.getInstance(choice.name);
			total = clij2.getCLIJ().getGPUMemoryInBytes();
			maxAllocation = clij2.getCLIJ().getClearCLContext().getDevice().getMaxMemoryAllocationSizeInBytes();
		}
		catch (Exception | LinkageError e) {
			throw new IllegalStateException(RichardsonLucyModelController.describeOpenCLFailure(e));
		}
		// the GUI's default: 80% of the device, rounded down to half a GB
		double budgetGB = gpuMemoryGB > 0 ? gpuMemoryGB : Math.floor(0.8 * total / (double) (1L << 30) * 2) / 2;
		long[] psfSize = new long[3];
		for (Img p : psfs) {
			for (int d = 0; d < 3; d++) psfSize[d] = Math.max(psfSize[d], p.dimension(d));
		}
		CellPlanner.Plan plan = CellPlanner.plan(volume, psfSize, new long[] { 10, 10, 10 },
			(long) (budgetGB * (1L << 30)), maxAllocation, CellPlanner.memoryFactor(accelerate), 1.0,
			CellPlanner.DEFAULT_Z_SPLIT_PENALTY);
		log.info("Deconvolution: " + plan.describe().replace('\n', ' '));
		if (!plan.feasible) throw new IllegalStateException(plan.describe().replace('\n', ' '));
		model.setUseCells(plan.needsCells());
		model.setXCellSize((int) plan.cellSize[0]);
		model.setYCellSize((int) plan.cellSize[1]);
		model.setzCellSize((int) plan.cellSize[2]);
	}

	/** One value for every entry, or one value per entry, separated by commas. */
	static float[] perChannel(String text, int n, String what) {
		String[] parts = text.trim().split("\\s*,\\s*");
		if (parts.length != 1 && parts.length != n) {
			throw new IllegalArgumentException("Expected 1 or " + n + " values for " + what + ", got " + parts.length + ": " + text);
		}
		float[] out = new float[n];
		for (int i = 0; i < n; i++) {
			try {
				out[i] = Float.parseFloat(parts[parts.length == 1 ? 0 : i]);
			}
			catch (NumberFormatException e) {
				throw new IllegalArgumentException("Not a number for " + what + ": " + text);
			}
		}
		return out;
	}
}
