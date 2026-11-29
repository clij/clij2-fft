package net.clij2fft.deconvolution;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import net.haesleinhuepf.clij.clearcl.ClearCL;
import net.haesleinhuepf.clij.clearcl.ClearCLDevice;
import net.haesleinhuepf.clij.clearcl.backend.ClearCLBackends;

import org.jocl.CL;
import org.jocl.Pointer;
import org.jocl.Sizeof;
import org.jocl.cl_device_id;

/**
 * The OpenCL devices to deconvolve on: one device, or several identical ones, which
 * then share the cells. The first choice, "Auto", is the best device (GPUs before
 * other devices, discrete GPUs before integrated ones, which report the computer's
 * shared memory as theirs, then the most memory) and every device with the same name.
 */
final class DeviceChoice {

	/** An OpenCL device; {@code index} is its position in CLIJ's device list. */
	static final class Device {
		final int index;
		final String name;
		final boolean gpu;
		/** Shares the computer's memory, as integrated GPUs do. */
		final boolean integrated;
		final long memoryBytes;

		Device(int index, String name, boolean gpu, boolean integrated, long memoryBytes) {
			this.index = index;
			this.name = name;
			this.gpu = gpu;
			this.integrated = integrated;
			this.memoryBytes = memoryBytes;
		}
	}

	/** Shown in the device list. */
	final String label;
	/** The devices' name, as CLIJ reports it. */
	final String name;
	/** Positions in CLIJ's device list, one per device. */
	final int[] indices;

	private DeviceChoice(String label, String name, int[] indices) {
		this.label = label;
		this.name = name;
		this.indices = indices;
	}

	@Override
	public String toString() {
		return label;
	}

	/** "Auto" first, then each device on its own. */
	static List<DeviceChoice> choices(List<Device> devices) {
		List<DeviceChoice> out = new ArrayList<>();
		if (devices.isEmpty()) return out;
		Device best = devices.stream().max(Comparator.<Device> comparingInt(d -> d.gpu ? 1 : 0)
			.thenComparingInt(d -> d.integrated ? 0 : 1)
			.thenComparingLong(d -> d.memoryBytes)
			.thenComparing(Comparator.<Device> comparingInt(d -> d.index).reversed())).get();
		int[] same = devices.stream().filter(d -> d.name.equals(best.name)).mapToInt(d -> d.index).toArray();
		out.add(new DeviceChoice("Auto: " + (same.length > 1 ? same.length + " x " : "") + best.name, best.name, same));
		for (Device d : devices) {
			boolean shared = devices.stream().filter(o -> o.name.equals(d.name)).count() > 1;
			out.add(new DeviceChoice(shared ? d.name + " (#" + (d.index + 1) + ")" : d.name, d.name, new int[] { d.index }));
		}
		return out;
	}

	/** The OpenCL devices, in CLIJ's order. */
	static List<Device> list() {
		ClearCL clearCL = new ClearCL(ClearCLBackends.getBestBackend());
		try {
			List<Device> devices = new ArrayList<>();
			List<ClearCLDevice> all = clearCL.getAllDevices();
			for (int i = 0; i < all.size(); i++) {
				ClearCLDevice d = all.get(i);
				devices.add(new Device(i, d.getName(), d.getType().isGPU(), sharesHostMemory(d), d.getGlobalMemorySizeInBytes()));
			}
			return devices;
		}
		finally {
			clearCL.close();
		}
	}

	/** Whether OpenCL reports the device as sharing the computer's memory; false if it can't tell. */
	private static boolean sharesHostMemory(ClearCLDevice d) {
		try {
			int[] value = new int[1];
			CL.clGetDeviceInfo((cl_device_id) d.getPeerPointer().getPointer(), CL.CL_DEVICE_HOST_UNIFIED_MEMORY,
				Sizeof.cl_int, Pointer.to(value), null);
			return value[0] != 0;
		}
		catch (RuntimeException | LinkageError e) {
			return false;
		}
	}
}
