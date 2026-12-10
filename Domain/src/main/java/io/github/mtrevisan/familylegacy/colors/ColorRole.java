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
package io.github.mtrevisan.familylegacy.colors;

import io.github.mtrevisan.familylegacy.colors.ColorChecks.Group;


/**
 * What a colour of the application means, and what it is in each {@link ColorTheme}: the screens, the reports, the charts and the files
 * that are written all ask for the colour of a role, they never write a colour of their own for something that carries a meaning.
 * Colours that only paint (paper, text, borders) are not roles.
 * <p>
 * A role belongs to a {@link Group}: the roles of a group are shown together, so they must be told apart ({@link ColorChecks}). A role has a
 * light and a dark value for each theme, the one for a light background and the one for a dark background (the roles that are painted as mid
 * tones, that read on both, have the same one).
 */
public enum ColorRole{

	/** The text of what is right, valid, nothing to fix. */
	OK(Group.STATES, true, 0x1A7F1A, 0x69BE6D, 0x1F6FB5, 0x7FD6F0, 0x117766, 0x4DD0B8),
	/** The text of what is to be looked at. */
	WARNING(Group.STATES, true, 0xAA6400, 0xFFB74D, 0x8F6000, 0xF2D24A, 0x996600, 0xF0C060),
	/** The text of an error, of what is invalid or overdue. */
	ERROR(Group.STATES, true, 0xB00020, 0xFF8986, 0xA3154A, 0xFF8A8A, 0xC2185B, 0xFF8CA6),
	/** The text of a link. */
	LINK(Group.LINK, true, 0x1565C0, 0x64B5F6, 0x5E3BB0, 0xA9A0FF, 0x4A2C8C, 0xA9A0FF),

	/** The bar of a life, in the timelines. */
	TRACK_LIFESPAN(Group.TRACKS, 0x817153, 0x7A6A4C, 0x7A6A4C),
	/** The bars of the events. */
	TRACK_EVENT(Group.TRACKS, 0x4678BE, 0x5566DD, 0xD6197F),
	/** The bars of the attributes. */
	TRACK_ATTRIBUTE(Group.TRACKS, 0x509660, 0x007888, 0x3F8A78),
	/** The bars of the context (what happened around the person). */
	TRACK_CONTEXT(Group.TRACKS, 0xBE8246, 0xD8420A, 0xB07800),
	/** The bars of a membership that has no role (the ones with a role take their colour from {@link ColorTheme#categorical(int)}). */
	TRACK_NO_ROLE(Group.TRACKS, 0x8C8C8C, 0x9A9A9A, 0x9A9A9A),
	/** The bar that is selected, among the other bars. */
	SELECTION(Group.TRACKS, 0xDC643C, 0xF5A800, 0xF08769),

	/** The box of a man in the charts. */
	SEX_MALE(Group.BOXES, 0xDBE8F7, 0xC6DCF3, 0xC8E8E2),
	/** The box of a woman in the charts. */
	SEX_FEMALE(Group.BOXES, 0xF7DBE8, 0xF6CF9E, 0xF6C8D4),
	/** The box of a person whose sex is not known, in the charts. */
	SEX_UNKNOWN(Group.BOXES, 0xEEEAE0, 0xECEBE4, 0xEFECE4),
	/** The outline of the person the chart is built around. */
	CHART_ROOT(Group.MARKS, 0xC0392B, 0xA3154A, 0x4A2C8C),

	/** The background of what comes from the first of two records that are compared. */
	DIFF_FROM_SOURCE(Group.DIFFERENCES, false, 0xDCEBFA, 0x1F3A57, 0xCCE4FC, 0x304854, 0xD8E4FC, 0x484890),
	/** The background of what comes from the second of two records that are compared. */
	DIFF_FROM_TARGET(Group.DIFFERENCES, false, 0xDFF2DF, 0x1F4A2A, 0xD8D890, 0x605424, 0xA8E4B4, 0x243C24),
	/** The background of two texts that disagree. */
	DIFF_CONFLICT(Group.DIFFERENCES, false, 0xF9D6D5, 0x5A2A29, 0xE4CCCC, 0x483024, 0xFCC0E4, 0x783C6C),
	/** The background of a record that is different from the one on the other side. */
	DIFF_REFERENCE(Group.DIFFERENCES, false, 0xF0A4A2, 0x8A3F3D, 0xC0C0FC, 0x3C489C, 0xD8C0FC, 0x483024),
	/** The background of what the user has edited. */
	DIFF_EDITED(Group.DIFFERENCES, false, 0xFFF3C4, 0x57481A, 0xFCE4C0, 0x3C2460, 0xF0E4B4, 0x54543C),

	/** The band of an attribute of residence, citizenship or nationality, in the strip of the lives. */
	ATTRIBUTE_PLACE(Group.ATTRIBUTES, 0x78AADC, 0x9C9CD8, 0x789CE4),
	/** The band of an attribute of work: occupation, education, military service, a title. */
	ATTRIBUTE_WORK(Group.ATTRIBUTES, 0x8CC88C, 0x789C60, 0x6CE46C),
	/** The band of an attribute of belief or of social standing: religion, caste, ethnicity. */
	ATTRIBUTE_BELIEF(Group.ATTRIBUTES, 0xD2B478, 0xB4CC60, 0xCC8460),
	/** The band of an attribute of a trait or a possession: a characteristic, a language, the children, the marriages. */
	ATTRIBUTE_TRAIT(Group.ATTRIBUTES, 0xC896C8, 0xA878FC, 0xB46CF0),
	/** The band of any other attribute. */
	ATTRIBUTE_OTHER(Group.ATTRIBUTES, 0xB4B4B4, 0xB4B4B4, 0xB4B4B4),

	/** The circle of the person a graph of the kinship is about. */
	FAN_SUBJECT(Group.FAN, 0xB07028, 0xD08A10, 0xC8541E),
	/** The circles of the other people in the graph of the kinship. */
	FAN_PERSON(Group.FAN, 0x4678AA, 0x2F62B0, 0x2F8F7F),
	/** The circles of the relatives of the person, in the graph of the kinship. */
	FAN_KIN(Group.FAN, 0xA5A096, 0xA5A096, 0xA5A096),
	/** The name that is selected in the graph of the kinship. */
	FAN_SELECTION(Group.FAN, 0xD23C32, 0x8E1B4F, 0x6A2C91),

	/** The padlock and the ring of a restricted record. */
	PRIVACY_RESTRICTED(Group.PRIVACY, 0xD98E04, 0xE8B400, 0xE6A000),
	/** The padlock and the ring of a confidential record. */
	PRIVACY_CONFIDENTIAL(Group.PRIVACY, 0xC62828, 0x5A2D91, 0xC2185B),

	/** The dot that marks what was changed. */
	CHANGED_MARK(Group.MARKS, 0xD32F2F, 0xA3154A, 0xC2185B);


	private final Group group;
	private final boolean text;
	/** For each built-in theme (in the order of {@link ColorTheme}), the colour for a light and for a dark background, {@code 0xRRGGBB}. */
	private final int[] values;
	private final boolean darkValue;


	/** The same colour on a light and on a dark background. */
	ColorRole(final Group group, final int standard, final int redGreen, final int blueYellow){
		this.group = group;
		text = false;
		values = new int[]{standard, standard, redGreen, redGreen, blueYellow, blueYellow};
		darkValue = false;
	}

	/** A colour for each background. */
	ColorRole(final Group group, final boolean text, final int standardLight, final int standardDark, final int redGreenLight,
			final int redGreenDark, final int blueYellowLight, final int blueYellowDark){
		this.group = group;
		this.text = text;
		values = new int[]{standardLight, standardDark, redGreenLight, redGreenDark, blueYellowLight, blueYellowDark};
		darkValue = true;
	}


	/** @return	The group of the colours that are shown together with this one, and so must be told apart. */
	public Group group(){
		return group;
	}

	/** @return	Whether the colour is the one of a text, that has to be read on the background (and not of a fill or a line). */
	public boolean isText(){
		return text;
	}

	/** @return	Whether the colour for a dark background is a colour of its own (a text, a background), and not the one of the light background. */
	public boolean hasDarkValue(){
		return darkValue;
	}


	/**
	 * @param theme	The theme.
	 * @param dark	Whether the background is dark.
	 * @return	The colour of the role, {@code 0xRRGGBB}.
	 */
	int rgb(final ColorTheme theme, final boolean dark){
		return values[theme.ordinal() * 2 + (dark? 1: 0)];
	}

}
