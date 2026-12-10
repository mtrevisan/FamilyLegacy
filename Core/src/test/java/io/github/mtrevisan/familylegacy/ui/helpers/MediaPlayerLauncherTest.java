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
package io.github.mtrevisan.familylegacy.ui.helpers;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;


class MediaPlayerLauncherTest{

	@Test
	void vlcStartsAtTheTime(){
		final Path file = Path.of("interview.mp3").toAbsolutePath();
		Assertions.assertEquals(List.of("/usr/bin/vlc", "--start-time=750", file.toString()),
			MediaPlayerLauncher.command("/usr/bin/vlc", Path.of("interview.mp3"), 750.9));
	}

	@Test
	void mpvStartsAtTheTime(){
		final Path file = Path.of("interview.mp4").toAbsolutePath();
		Assertions.assertEquals(List.of("/usr/bin/mpv", "--start=5", file.toString()),
			MediaPlayerLauncher.command("/usr/bin/mpv", Path.of("interview.mp4"), 5.));
	}

	@Test
	void anotherPlayerHasNoCommand(){
		Assertions.assertNull(MediaPlayerLauncher.command("/usr/bin/other", Path.of("a.mp3"), 5.));
	}

}
