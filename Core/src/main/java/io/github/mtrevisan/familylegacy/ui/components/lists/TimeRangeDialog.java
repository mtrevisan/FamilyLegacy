/**
 * Copyright (c) 2026 Mauro Trevisan
 * <p>
 * Permission is hereby granted, free of charge, to any person
 * obtaining a copy of this software and associated documentation
 * files (the "Software"), to deal in the Software without
 * restriction, including without limitation the rights to use,
 * copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the
 * Software is furnished to do so, subject to the following
 * conditions:
 * <p>
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 * <p>
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND,
 * EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES
 * OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND
 * NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT
 * HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING
 * FROM, OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR
 * OTHER DEALINGS IN THE SOFTWARE.
 */
package io.github.mtrevisan.familylegacy.ui.components.lists;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.ui.components.markdown.Timecode;
import io.github.mtrevisan.familylegacy.ui.helpers.CancellableTask;
import io.github.mtrevisan.familylegacy.ui.helpers.DialogChangeGuard;
import io.github.mtrevisan.familylegacy.ui.helpers.GUIHelper;
import io.github.mtrevisan.familylegacy.ui.helpers.MessageDialogs;
import io.github.mtrevisan.familylegacy.ui.helpers.TextRendering;
import io.github.mtrevisan.familylegacy.ui.helpers.ThemeColors;
import net.miginfocom.swing.MigLayout;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.UnsupportedAudioFileException;
import javax.swing.BorderFactory;
import javax.swing.JDialog;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.SwingWorker;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Window;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.concurrent.ExecutionException;
import java.util.function.BiConsumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;


// TODO test
/**
 * Dialog for selecting a time range within an audio document with waveform visualization.
 */
public class TimeRangeDialog extends JDialog{

	private static final Logger LOGGER = LoggerFactory.getLogger(TimeRangeDialog.class);

	/** {@code [[hh:]mm:]ss[.fff]}. */
	private static final Pattern TIME = Pattern.compile("(?:(?:(\\d{1,3}):)?(\\d{1,2}):)?(\\d{1,6})(?:\\.(\\d{1,3}))?");


	private JTextField startField;
	private JTextField endField;
	private WaveformPanel waveformPanel;
	private JScrollPane waveformScrollPane;

	private boolean isSaved;
	private long loadTicket;
	private final CancellableTask loadTask = new CancellableTask();


	public static TimeRangeDialog create(final Window parent){
		final TimeRangeDialog dialog = new TimeRangeDialog(parent);
		dialog.initialize();

		return dialog;
	}


	private TimeRangeDialog(final Window parent){
		super(parent, ModalityType.APPLICATION_MODAL);
	}


	private void initialize(){
		initComponents();
		initLayout();

		pack();

		setMinimumSize(new Dimension(600, 400));
		setLocationRelativeTo(getOwner());
	}

	private void initComponents(){
		setTitle(I18N.t("dialog.preferred.time_range.title"));

		startField = new JTextField(10);
		endField = new JTextField(10);

		waveformPanel = new WaveformPanel();
		waveformPanel.onSelection((from, to) -> {
			startField.setText(Timecode.format(from));
			endField.setText(Timecode.format(to));
		});
		waveformScrollPane = new JScrollPane(waveformPanel);
		waveformScrollPane.setBorder(BorderFactory.createEtchedBorder());
		waveformScrollPane.getHorizontalScrollBar().setUnitIncrement(20);
	}

	private void initLayout(){
		setLayout(new MigLayout("ins 10,hidemode 3,fill,wrap 1", "[grow,fill]", "[grow,push]10[]10[]"));

		add(waveformScrollPane, "grow,push");

		final JPanel contentPanel = GUIHelper.createLabelFieldPanel(0, "[grow,fill]");
		GUIHelper.addComponent(contentPanel, GUIHelper.labelFor(I18N.l("dialog.preferred.time_range.start"), startField));
		GUIHelper.addComponent(contentPanel, startField);
		GUIHelper.addComponent(contentPanel, GUIHelper.labelFor(I18N.l("dialog.preferred.time_range.end"), endField));
		GUIHelper.addComponent(contentPanel, endField);
		add(contentPanel, "growx");

		final JPanel buttonPanel = GUIHelper.createButtonPanel(this,
			this::save,
			DialogChangeGuard.guard(this, () -> setVisible(false)));
		add(buttonPanel, "growx");
	}

	public void loadData(final String uri, final String start, final String end){
		isSaved = false;
		startField.setText(start != null ? start : StringUtils.EMPTY);
		endField.setText(end != null ? end : StringUtils.EMPTY);

		loadAudioWaveform(uri);
	}

	private void loadAudioWaveform(final String uri){
		final long ticket = ++loadTicket;
		loadTask.cancel();
		waveformPanel.setPeaks(null);
		if(StringUtils.isBlank(uri))
			return;

		//the audio is read, converted and reduced to its peaks, off the event dispatch thread
		loadTask.start(new SwingWorker<int[], Void>(){
			@Override
			protected int[] doInBackground() throws Exception{
				final File file = new File(uri);
				if(!file.exists())
					return null;

				try(final AudioInputStream source = AudioSystem.getAudioInputStream(file)){
					final AudioFormat sourceFormat = source.getFormat();
					//(what the selection on the waveform is measured against; unknown when the stream does not say)
					waveformPanel.setDuration(source.getFrameLength() > 0 && sourceFormat.getFrameRate() > 0
						? source.getFrameLength() / (double)sourceFormat.getFrameRate(): 0.);
					//the waveform is drawn from 16-bit signed little-endian samples, whatever the format of the file
					final AudioFormat target = new AudioFormat(AudioFormat.Encoding.PCM_SIGNED, sourceFormat.getSampleRate(), 16,
						sourceFormat.getChannels(), 2 * sourceFormat.getChannels(), sourceFormat.getSampleRate(), false);
					if(sourceFormat.matches(target))
						return readPeaks(source, target.getFrameSize());

					try(final AudioInputStream converted = AudioSystem.getAudioInputStream(target, source)){
						return readPeaks(converted, target.getFrameSize());
					}
				}
			}

			@Override
			protected void done(){
				if(ticket != loadTicket)
					return;

				try{
					waveformPanel.setPeaks(get());
				}
				catch(final InterruptedException ie){
					Thread.currentThread().interrupt();
				}
				catch(final ExecutionException ee){
					//a format that the platform cannot decode (mp3, mp4, ...) is normal: no waveform, no error
					if(ee.getCause() instanceof UnsupportedAudioFileException)
						LOGGER.debug("No waveform for {}: {}", uri, ee.getCause().getMessage());
					else
						LOGGER.error("Error loading audio waveform", ee.getCause());
					waveformPanel.setPeaks(null);
				}
			}
		});
	}

	/**
	 * Reads 16-bit signed little-endian PCM while streaming, keeping only the peaks of the first channel: a minute of audio is about
	 * 10 MB, an hour 600 MB, the peaks are at most {@link PeakReducer#MAX_PEAKS} values whatever the length.
	 *
	 * @param stream	The 16-bit PCM stream.
	 * @param frameSize	The bytes of a frame (all the channels).
	 * @return	The peaks (absolute values, 0 to 32768), in time order.
	 */
	static int[] readPeaks(final AudioInputStream stream, final int frameSize) throws IOException{
		final PeakReducer reducer = new PeakReducer();
		final byte[] buffer = new byte[frameSize * 8192];
		int read;
		while((read = stream.readNBytes(buffer, 0, buffer.length)) > 0){
			for(int index = 0; index + 1 < read; index += frameSize)
				reducer.add(Math.abs((buffer[index + 1] << 8) | (buffer[index] & 0xFF)));
			if(Thread.currentThread().isInterrupted())
				return null;
		}
		return reducer.peaks();
	}

	/** Keeps the maximum of consecutive samples, merging pairs of buckets whenever the storage is full. */
	static final class PeakReducer{

		static final int MAX_PEAKS = 8192;

		private final int[] peaks = new int[MAX_PEAKS];
		private int count;
		/** Samples per bucket. */
		private int bucketSize = 1;
		private int current;
		private int currentSamples;


		void add(final int value){
			current = Math.max(current, value);
			currentSamples ++;
			if(currentSamples < bucketSize)
				return;

			if(count == MAX_PEAKS){
				//merge the buckets two by two, the one just completed goes on as the first half of a double-sized bucket
				merge();
				return;
			}
			peaks[count ++] = current;
			current = 0;
			currentSamples = 0;
		}

		private void merge(){
			for(int i = 0; i < MAX_PEAKS / 2; i ++)
				peaks[i] = Math.max(peaks[2 * i], peaks[2 * i + 1]);
			count = MAX_PEAKS / 2;
			bucketSize *= 2;
		}

		int[] peaks(){
			if(currentSamples > 0){
				if(count == MAX_PEAKS)
					merge();
				peaks[count ++] = current;
				current = 0;
				currentSamples = 0;
			}
			return Arrays.copyOf(peaks, count);
		}

	}

	@Override
	public void dispose(){
		loadTicket ++;
		loadTask.cancel();

		super.dispose();
	}

	public void save(){
		final Problem problem = validate(startField.getText(), endField.getText());
		if(problem != null){
			final JTextField field = (problem == Problem.INVALID_END? endField: startField);
			final String message = (problem == Problem.START_AFTER_END
				? I18N.t("validation.time_range.order")
				: I18N.tf("validation.time_range.invalid",
					I18N.t(problem == Problem.INVALID_END? "dialog.preferred.time_range.end": "dialog.preferred.time_range.start")));
			MessageDialogs.show(this, message, I18N.t("validation.title"), JOptionPane.ERROR_MESSAGE);
			field.requestFocusInWindow();
			return;
		}

		isSaved = true;

		setVisible(false);
	}

	/** What is wrong with a time range. */
	enum Problem{INVALID_START, INVALID_END, START_AFTER_END}

	/**
	 * Checks the times of a range: each one is empty (no limit) or a time as {@code hh:mm:ss}, {@code mm:ss} or seconds, with an
	 * optional fraction of a second ({@code .fff}); the start must not be after the end.
	 *
	 * @param start	The start time as typed.
	 * @param end	The end time as typed.
	 * @return	The first problem found, or {@code null} if the range is acceptable.
	 */
	static Problem validate(final String start, final String end){
		final double startSeconds = parseSeconds(start);
		if(Double.isNaN(startSeconds))
			return Problem.INVALID_START;
		final double endSeconds = parseSeconds(end);
		if(Double.isNaN(endSeconds))
			return Problem.INVALID_END;
		if(!Double.isInfinite(startSeconds) && !Double.isInfinite(endSeconds) && startSeconds > endSeconds)
			return Problem.START_AFTER_END;

		return null;
	}

	/**
	 * @param time	A time as {@code hh:mm:ss[.fff]}, {@code mm:ss[.fff]} or {@code ss[.fff]}, or blank.
	 * @return	The time in seconds, {@link Double#POSITIVE_INFINITY} if blank (no limit, to be compared as no limit), or
	 * 	{@link Double#NaN} if it is not a valid time.
	 */
	static double parseSeconds(final String time){
		if(StringUtils.isBlank(time))
			return Double.POSITIVE_INFINITY;

		final Matcher matcher = TIME.matcher(time.trim());
		if(!matcher.matches())
			return Double.NaN;

		final String hours = matcher.group(1);
		final String minutes = matcher.group(2);
		final long seconds = Long.parseLong(matcher.group(3));
		//with hours or minutes written, minutes and seconds are sexagesimal digits
		if(minutes != null && (seconds > 59 || (hours != null && Long.parseLong(minutes) > 59)))
			return Double.NaN;

		final String fraction = matcher.group(4);
		return (hours != null? Long.parseLong(hours) * 3600.: 0.)
			+ (minutes != null? Long.parseLong(minutes) * 60.: 0.)
			+ seconds
			+ (fraction != null? Double.parseDouble("0." + fraction): 0.);
	}

	public boolean isSaved(){
		return isSaved;
	}

	public String getStart(){
		return startField.getText().trim();
	}

	public String getEnd(){
		return endField.getText().trim();
	}

	/**
	 * Custom panel for rendering audio waveform and selecting time regions.
	 */
	private static class WaveformPanel extends JPanel{

		private int[] peaks;
		private Point startDrag;
		private Point endDrag;
		/** The length of the audio in seconds, 0 if it is not known. */
		private volatile double durationSeconds;
		/** Told the start and the end (in seconds) of the region that the user dragged on the waveform. */
		private java.util.function.BiConsumer<Double, Double> selectionListener;

		void setDuration(final double seconds){
			durationSeconds = seconds;
		}

		void onSelection(final BiConsumer<Double, Double> listener){
			selectionListener = listener;
		}

		/** The background follows the theme, also when it is changed while the window is open. */
		@Override
		public void updateUI(){
			super.updateUI();
			setBackground(ThemeColors.field());
		}

		public WaveformPanel(){
			setBackground(ThemeColors.field());

			final MouseAdapter mouseAdapter = new MouseAdapter(){
				@Override
				public void mousePressed(final MouseEvent e){
					startDrag = e.getPoint();
					endDrag = startDrag;
					repaint();
				}

				@Override
				public void mouseDragged(final MouseEvent e){
					endDrag = e.getPoint();
					repaint();
				}

				@Override
				public void mouseReleased(final MouseEvent e){
					endDrag = e.getPoint();
					repaint();
					if(startDrag == null || selectionListener == null || durationSeconds <= 0. || getWidth() <= 0
							|| Math.abs(endDrag.x - startDrag.x) < 3)
						return;

					//the region as seconds of the audio: the whole width is the whole length
					final double from = Math.clamp(Math.min(startDrag.x, endDrag.x) / (double)getWidth(), 0., 1.) * durationSeconds;
					final double to = Math.clamp(Math.max(startDrag.x, endDrag.x) / (double)getWidth(), 0., 1.) * durationSeconds;
					selectionListener.accept(from, to);
				}
			};
			addMouseListener(mouseAdapter);
			addMouseMotionListener(mouseAdapter);
		}

		public void setPeaks(final int[] peaks){
			this.peaks = peaks;
			this.startDrag = null;
			this.endDrag = null;
			repaint();
		}

		@Override
		protected void paintComponent(final Graphics g){
			super.paintComponent(g);

			if(peaks == null || peaks.length == 0){
				final Graphics2D g2 = TextRendering.apply((Graphics2D)g.create());
				try{
					g2.setColor(ThemeColors.muted());
					g2.drawString(I18N.t("text.time_range.no_waveform"), 20, 30);
				}
				finally{
					g2.dispose();
				}
				return;
			}

			final Graphics2D g2 = (Graphics2D)g.create();
			final int width = getWidth();
			final int height = getHeight();
			if(width <= 0){
				g2.dispose();
				return;
			}
			final int centerY = height / 2;

			g2.setColor(new Color(100, 150, 220));
			final int count = peaks.length;
			for(int x = 0; x < width; x ++){
				final int from = (int)((long)x * count / width);
				if(from >= count)
					break;
				final int to = Math.max(from + 1, (int)((long)(x + 1) * count / width));
				int peak = 0;
				for(int i = from; i < to && i < count; i ++)
					peak = Math.max(peak, peaks[i]);

				final int sampleHeight = (int)(peak / 32768. * centerY);
				g2.drawLine(x, centerY - sampleHeight, x, centerY + sampleHeight);
			}

			if(startDrag != null && endDrag != null){
				final int x = Math.min(startDrag.x, endDrag.x);
				final int widthSel = Math.abs(startDrag.x - endDrag.x);
				g2.setColor(new Color(0, 120, 215, 60));
				g2.fillRect(x, 0, widthSel, height);
				g2.setColor(new Color(0, 120, 215, 200));
				g2.setStroke(new BasicStroke(1.5f));
				g2.drawRect(x, 0, widthSel, height);
			}

			g2.dispose();
		}
	}

}
