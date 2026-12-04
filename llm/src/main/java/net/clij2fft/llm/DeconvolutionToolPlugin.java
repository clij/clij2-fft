package net.clij2fft.llm;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.swing.SwingUtilities;

import org.scijava.command.CommandService;
import org.scijava.plugin.Parameter;
import org.scijava.plugin.Plugin;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;

import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import ij.ImagePlus;
import ij.WindowManager;
import net.clij2fft.deconvolution.RichardsonLucyGUI;
import net.clij2fft.deconvolution.RichardsonLucyGUICommand;
import sc.fiji.llm.tools.AbstractAiToolPlugin;
import sc.fiji.llm.tools.AiToolPlugin;
import sc.fiji.llm.tools.ToolRecommendationUtils;

/**
 * Tools that drive the CLIJ 3D Deconvolution window (clij2-fft) as a person would: open it,
 * read and change its settings, preview the PSF, press Run and follow the run.
 */
@Plugin(type = AiToolPlugin.class)
public class DeconvolutionToolPlugin extends AbstractAiToolPlugin {

	static final String GUIDE = "clij2fft-deconvolution";
	static final String RESULT_PREFIX = "Deconvolved ";
	private static final int DEFAULT_WAIT_SECONDS = 30, MAX_WAIT_SECONDS = 60;

	@Parameter
	private CommandService commandService;

	// the last run started with fiji_clij2fft_run, which fiji_clij2fft_run_status follows
	private volatile Run run;

	private static final class Run {
		final int logStart;
		final Set<Integer> imagesBefore;
		final long startMillis = System.currentTimeMillis();

		Run(int logStart, Set<Integer> imagesBefore) {
			this.logStart = logStart;
			this.imagesBefore = imagesBefore;
		}
	}

	public DeconvolutionToolPlugin() {
		super(DeconvolutionToolPlugin.class);
	}

	@Override
	public String getName() {
		return "CLIJ2-FFT Deconvolution";
	}

	@Tool(name = "fiji_clij2fft_open", value = "Open the CLIJ 3D Deconvolution window (Richardson-Lucy deconvolution of 3D "
		+ "images on the GPU, from clij2-fft), or bring it to the front. Returns every setting with its value and what it "
		+ "means. Read guide " + GUIDE + " before a first deconvolution.")
	public String open() {
		RichardsonLucyGUI gui = openWindow();
		boolean opened = false;
		if (gui == null) {
			commandService.run(RichardsonLucyGUICommand.class, true);
			gui = waitForWindow(20);
			if (gui == null) return jsonError("The CLIJ 3D Deconvolution window did not open within 20 seconds",
				ErrorOptions.withGuides(GUIDE));
			opened = true;
		}
		else {
			SwingUtilities.invokeLater(gui::toFront);
		}
		JsonObject result = new JsonObject();
		result.addProperty("opened", opened);
		result.addProperty("running", gui.isRunning());
		result.add("settings", settingsWithDescriptions(gui));
		ToolRecommendationUtils.addToolRecommendations(result, "fiji_clij2fft_settings_set", "fiji_clij2fft_psf_preview",
			"fiji_clij2fft_run");
		ToolRecommendationUtils.addGuideRecommendations(result, GUIDE);
		return result.toString();
	}

	@Tool(name = "fiji_clij2fft_settings_read", value = "Read the settings of the CLIJ 3D Deconvolution window and whether "
		+ "a deconvolution is running. Pass include_descriptions as true to also get what each setting means.")
	public String readSettings(@P(name = "include_descriptions", value = "When true, add each setting's description; "
		+ "default false", required = false) Boolean includeDescriptions) {
		RichardsonLucyGUI gui = openWindow();
		if (gui == null) return notOpen();
		JsonObject result = new JsonObject();
		result.addProperty("running", gui.isRunning());
		result.add("settings", Boolean.TRUE.equals(includeDescriptions) ? settingsWithDescriptions(gui) : settings(gui));
		return result.toString();
	}

	@Tool(name = "fiji_clij2fft_settings_set", value = "Change settings of the CLIJ 3D Deconvolution window, as a person "
		+ "would in the window. Pass a JSON object of setting names to values, for example {\"psf_type\": \"Gibson-Lanni\", "
		+ "\"numerical_aperture\": 1.4, \"iterations\": 100}. Per-channel settings take a list with one value per input "
		+ "channel, or one value for every channel. input is applied first and psf_type second, since the per-channel "
		+ "fields follow the input image. Returns the settings that could not be set with the reason, the new values, "
		+ "and the messages the window logged.")
	public String setSettings(@P(name = "settings", value = "JSON object of setting names to values; the names are those "
		+ "fiji_clij2fft_settings_read returns") String settingsJson) {
		RichardsonLucyGUI gui = openWindow();
		if (gui == null) return notOpen();
		if (gui.isRunning()) return jsonError("A deconvolution is running; change settings when it is done",
			ErrorOptions.withTool("fiji_clij2fft_run_status"));
		JsonObject requested;
		try {
			JsonElement parsed = JsonParser.parseString(settingsJson == null ? "" : settingsJson);
			if (!parsed.isJsonObject()) return jsonError("settings must be a JSON object of setting names to values",
				ErrorOptions.withTool("fiji_clij2fft_settings_read"));
			requested = parsed.getAsJsonObject();
		}
		catch (JsonParseException e) {
			return jsonError("settings is not valid JSON: " + e.getMessage(), ErrorOptions.withTool("fiji_clij2fft_settings_read"));
		}

		List<String> order = new ArrayList<>();
		for (String first : new String[] { "input", "psf_type" }) {
			if (requested.has(first)) order.add(first);
		}
		for (String name : requested.keySet()) {
			if (!order.contains(name)) order.add(name);
		}

		int logStart = gui.getLogLineCount();
		JsonArray applied = new JsonArray();
		JsonObject errors = new JsonObject();
		for (String name : order) {
			try {
				gui.setSetting(name, fromJson(requested.get(name)));
				applied.add(name);
			}
			catch (RuntimeException e) {
				errors.addProperty(name, e.getMessage());
			}
		}
		JsonObject result = new JsonObject();
		result.add("applied", applied);
		if (errors.size() > 0) result.add("errors", errors);
		result.add("settings", settings(gui));
		addLog(result, gui, logStart);
		return result.toString();
	}

	@Tool(name = "fiji_clij2fft_psf_preview", value = "Make the PSF(s) the next Run would use, one per input channel from "
		+ "the chosen PSF tab, without deconvolving. Gibson-Lanni and Gaussian PSFs open as images; extracting from beads "
		+ "opens the thresholded beads and the extracted PSF; a measured PSF is already open. Use it to check a PSF before "
		+ "a long run. Returns the images it opened and the messages the window logged.")
	public String previewPsf() {
		RichardsonLucyGUI gui = openWindow();
		if (gui == null) return notOpen();
		if (gui.isRunning()) return jsonError("A deconvolution is running; preview the PSF when it is done",
			ErrorOptions.withTool("fiji_clij2fft_run_status"));
		Set<Integer> before = openImageIds();
		int logStart = gui.getLogLineCount();
		boolean made;
		try {
			made = gui.previewPSF();
		}
		catch (RuntimeException e) {
			return jsonError("The PSF preview failed: " + e.getMessage(), ErrorOptions.withGuides(GUIDE));
		}
		JsonObject result = new JsonObject();
		result.addProperty("made", made);
		result.add("new_images", imagesSince(before));
		addLog(result, gui, logStart);
		return result.toString();
	}

	@Tool(name = "fiji_clij2fft_run", value = "Press Run in the CLIJ 3D Deconvolution window: deconvolve the input image "
		+ "with the current settings. Waits up to wait_seconds for the run to finish. A run still going reports status "
		+ "running; follow it with fiji_clij2fft_run_status. The result opens as a new image titled 'Deconvolved <input "
		+ "title>'; status stopped means there is no result, and the warnings say why.")
	public String startRun(@P(name = "wait_seconds", value = "Seconds to wait for the run to finish, 0 to "
		+ MAX_WAIT_SECONDS + "; default " + DEFAULT_WAIT_SECONDS, required = false) Integer waitSeconds) {
		RichardsonLucyGUI gui = openWindow();
		if (gui == null) return notOpen();
		if (gui.isRunning()) return jsonError("A deconvolution is already running", ErrorOptions.withTool("fiji_clij2fft_run_status"));
		Run started = new Run(gui.getLogLineCount(), openImageIds());
		run = started;
		try {
			gui.pressRun();
		}
		catch (RuntimeException e) {
			return jsonError("Run failed before the deconvolution started: " + e.getMessage(), ErrorOptions.withGuides(GUIDE));
		}
		return status(gui, started, waitSeconds);
	}

	@Tool(name = "fiji_clij2fft_run_status", value = "Report on the run started with fiji_clij2fft_run: status running, "
		+ "finished (with result_image) or stopped (no result; see warnings), the window's log since the run started, "
		+ "and the images it opened. Waits up to wait_seconds while the run is still going.")
	public String runStatus(@P(name = "wait_seconds", value = "Seconds to wait while the run is going, 0 to "
		+ MAX_WAIT_SECONDS + "; default " + DEFAULT_WAIT_SECONDS, required = false) Integer waitSeconds) {
		RichardsonLucyGUI gui = openWindow();
		if (gui == null) return notOpen();
		Run current = run;
		if (current == null) return jsonError("No run was started with fiji_clij2fft_run", ErrorOptions.withTool("fiji_clij2fft_run"));
		return status(gui, current, waitSeconds);
	}

	private String status(RichardsonLucyGUI gui, Run r, Integer waitSeconds) {
		int wait = Math.max(0, Math.min(MAX_WAIT_SECONDS, waitSeconds == null ? DEFAULT_WAIT_SECONDS : waitSeconds));
		long until = System.currentTimeMillis() + 1000L * wait;
		try {
			while (gui.isRunning() && System.currentTimeMillis() < until) Thread.sleep(250);
		}
		catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
		boolean running = gui.isRunning();
		JsonArray newImages = imagesSince(r.imagesBefore);
		JsonObject resultImage = null;
		for (JsonElement image : newImages) {
			if (image.getAsJsonObject().get("title").getAsString().startsWith(RESULT_PREFIX)) resultImage = image.getAsJsonObject();
		}

		JsonObject result = new JsonObject();
		result.addProperty("status", running ? "running" : resultImage != null ? "finished" : "stopped");
		result.addProperty("elapsed_seconds", Math.round((System.currentTimeMillis() - r.startMillis) / 100.0) / 10.0);
		if (resultImage != null) result.add("result_image", resultImage);
		result.add("new_images", newImages);
		addLog(result, gui, r.logStart);
		if (running) ToolRecommendationUtils.addToolRecommendations(result, "fiji_clij2fft_run_status");
		return result.toString();
	}

	// ---- helpers ----

	/** The deconvolution window if it is open and showing, else null. */
	private static RichardsonLucyGUI openWindow() {
		RichardsonLucyGUI gui = RichardsonLucyGUICommand.getOpenGUI();
		return gui != null && gui.isVisible() ? gui : null;
	}

	private static RichardsonLucyGUI waitForWindow(int seconds) {
		long until = System.currentTimeMillis() + 1000L * seconds;
		try {
			while (System.currentTimeMillis() < until) {
				RichardsonLucyGUI gui = openWindow();
				if (gui != null) return gui;
				Thread.sleep(100);
			}
		}
		catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
		return null;
	}

	private String notOpen() {
		return jsonError("The CLIJ 3D Deconvolution window is not open", ErrorOptions.withTool("fiji_clij2fft_open"));
	}

	private static JsonObject settings(RichardsonLucyGUI gui) {
		JsonObject out = new JsonObject();
		gui.getSettings().forEach((name, value) -> out.add(name, toJson(value)));
		return out;
	}

	private static JsonObject settingsWithDescriptions(RichardsonLucyGUI gui) {
		Map<String, String> descriptions = gui.getSettingDescriptions();
		JsonObject out = new JsonObject();
		gui.getSettings().forEach((name, value) -> {
			JsonObject setting = new JsonObject();
			setting.add("value", toJson(value));
			setting.addProperty("description", descriptions.get(name));
			out.add(name, setting);
		});
		return out;
	}

	/** The window's log from {@code from} on, and its warnings on their own. */
	private static void addLog(JsonObject result, RichardsonLucyGUI gui, int from) {
		JsonArray log = new JsonArray(), warnings = new JsonArray();
		for (String line : gui.getLog(from)) {
			log.add(line);
			if (line.startsWith("WARNING: ")) warnings.add(line.substring("WARNING: ".length()));
		}
		result.add("log", log);
		if (warnings.size() > 0) result.add("warnings", warnings);
	}

	private static Set<Integer> openImageIds() {
		Set<Integer> ids = new HashSet<>();
		int[] list = WindowManager.getIDList();
		if (list != null) for (int id : list) ids.add(id);
		return ids;
	}

	private static JsonArray imagesSince(Set<Integer> before) {
		JsonArray out = new JsonArray();
		int[] list = WindowManager.getIDList();
		if (list == null) return out;
		for (int id : list) {
			if (before.contains(id)) continue;
			ImagePlus imp = WindowManager.getImage(id);
			if (imp == null) continue;
			JsonObject image = new JsonObject();
			image.addProperty("id", id);
			image.addProperty("title", imp.getTitle());
			out.add(image);
		}
		return out;
	}

	/** A setting's value as JSON; floats as their shortest decimal (2.0E-4, not 1.9999999494757503E-4). */
	static JsonElement toJson(Object value) {
		if (value == null) return JsonNull.INSTANCE;
		if (value instanceof Float) return new JsonPrimitive(Double.valueOf(value.toString()));
		if (value instanceof Number) return new JsonPrimitive((Number) value);
		if (value instanceof Boolean) return new JsonPrimitive((Boolean) value);
		if (value instanceof Iterable) {
			JsonArray array = new JsonArray();
			for (Object item : (Iterable<?>) value) array.add(toJson(item));
			return array;
		}
		return new JsonPrimitive(String.valueOf(value));
	}

	/** A JSON value as the GUI's setSetting takes it: Double, Boolean, String, or a List of those. */
	static Object fromJson(JsonElement json) {
		if (json == null || json.isJsonNull()) throw new IllegalArgumentException("No value");
		if (json.isJsonObject()) throw new IllegalArgumentException("Expected a value or a list, not an object");
		if (json.isJsonArray()) {
			List<Object> list = new ArrayList<>();
			for (JsonElement item : json.getAsJsonArray()) list.add(fromJson(item));
			return list;
		}
		JsonPrimitive p = json.getAsJsonPrimitive();
		if (p.isBoolean()) return p.getAsBoolean();
		if (p.isNumber()) return p.getAsDouble();
		return p.getAsString();
	}
}
