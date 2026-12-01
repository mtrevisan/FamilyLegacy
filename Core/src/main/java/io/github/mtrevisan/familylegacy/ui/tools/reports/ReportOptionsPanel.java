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
package io.github.mtrevisan.familylegacy.ui.tools.reports;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.preferences.UxLevel;
import io.github.mtrevisan.familylegacy.privacy.LivingPrivacy;
import io.github.mtrevisan.familylegacy.privacy.PrivacyPolicy;
import io.github.mtrevisan.familylegacy.reports.CitationStyle;
import io.github.mtrevisan.familylegacy.reports.ConflictConfidence;
import io.github.mtrevisan.familylegacy.reports.ConflictFilter;
import io.github.mtrevisan.familylegacy.reports.ConflictRecordType;
import io.github.mtrevisan.familylegacy.reports.GenerationOrder;
import io.github.mtrevisan.familylegacy.reports.GivenNameStyle;
import io.github.mtrevisan.familylegacy.reports.HypothesisFilter;
import io.github.mtrevisan.familylegacy.reports.HypothesisRecordType;
import io.github.mtrevisan.familylegacy.reports.MediaPlacement;
import io.github.mtrevisan.familylegacy.reports.NumberingSystem;
import io.github.mtrevisan.familylegacy.reports.OptionState;
import io.github.mtrevisan.familylegacy.reports.PersonOrder;
import io.github.mtrevisan.familylegacy.reports.PortraitMode;
import io.github.mtrevisan.familylegacy.reports.ReportConfig;
import io.github.mtrevisan.familylegacy.reports.ReportOption;
import io.github.mtrevisan.familylegacy.reports.StoryPlacement;
import io.github.mtrevisan.familylegacy.reports.SurnamePeriod;
import io.github.mtrevisan.familylegacy.reports.SurnamePlaceLevel;
import io.github.mtrevisan.familylegacy.reports.TextPlacement;
import io.github.mtrevisan.familylegacy.reports.i18n.ReportDateFormat;
import io.github.mtrevisan.familylegacy.reports.i18n.ReportLanguage;
import io.github.mtrevisan.familylegacy.reports.index.CollateralScope;
import io.github.mtrevisan.familylegacy.ui.bindings.ComboBoxSearch;
import io.github.mtrevisan.familylegacy.ui.features.FeatureVisibilityService;
import io.github.mtrevisan.reports.ImageAlignment;
import net.miginfocom.swing.MigLayout;

import javax.swing.BorderFactory;
import javax.swing.DefaultComboBoxModel;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JTextField;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.awt.LayoutManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;


/**
 * Swing panel exposing every {@link ReportConfig} option.
 *
 * <p>The panel is a flat form composed of titled groups. Each group mirrors
 * a logical cluster of the configuration record, so the user can reason
 * about the report in terms of intent (privacy, content, diagnostics, ...)
 * rather than by the underlying field order.</p>
 *
 * <p>Groups that lay their checkboxes out in two columns use
 * {@link GridLayout} rather than {@link MigLayout}: because {@code GridLayout}
 * forces both columns to the same width (half of the panel minus the gap),
 * the split point is identical across every two-column group, and the
 * checkboxes of the second column line up vertically from section to
 * section. With {@code MigLayout} each group would compute its own column
 * widths from its own natural content, producing the misalignment this
 * layout is designed to prevent.</p>
 *
 * <p>The panel shows only what the report does with the options: an option that has no effect on it is not shown (and a group left
 * without options disappears), an option that the report always applies is shown on and cannot be changed. See
 * {@link OptionState}.</p>
 *
 * <p>{@link #toConfig(ReportLanguage)} reads the current state of the widgets
 * and returns a fresh immutable {@link ReportConfig}. The panel itself holds
 * no state beyond the widgets, so it can be shown, hidden or rebuilt without
 * leaking anything.</p>
 */
public final class ReportOptionsPanel extends JPanel{

	private final Function<ReportOption, OptionState> states;
	private final FeatureVisibilityService features;
	/** The options that the report always applies: they are on, whatever the configuration the panel was seeded with. */
	private final List<JCheckBox> alwaysOn = new ArrayList<>();


	/* ======================================================================
	 *                          Privacy
	 * ====================================================================== */

	private final JComboBox<PrivacyPolicy> privacyPolicy = createPrivacyPolicyCombo();
	private final JComboBox<LivingPrivacy> livingPrivacy = createLivingPrivacyCombo();
	private final JCheckBox showPrivacyDetails = cb("show_privacy_details");
	private final JCheckBox audit = cb("audit_trail");
	private final JCheckBox header = cb("document_header");


	/* ======================================================================
	 *                          Narrative
	 * ====================================================================== */

	private final JCheckBox introduction = cb("introduction");
	private final JCheckBox paternal = cb("paternal_ancestry");
	private final JCheckBox maternal = cb("maternal_ancestry");
	private final JCheckBox descendants = cb("descendants");
	private final JCheckBox directRel = cb("direct_relations");
	private final JCheckBox indirectRel = cb("indirect_relations");
	private final JComboBox<CollateralScope> collaterals = createCollateralCombo();
	private final JComboBox<Integer> generations = createGenerationsCombo();
	private final JComboBox<Integer> firstGeneration = intCombo(new Integer[]{0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 12, 15, 20},
		"text.report.first_generation.subject");
	private final JComboBox<GenerationOrder> generationOrder = enumCombo(GenerationOrder.values(), "enum.generation_order.");
	private final JComboBox<PersonOrder> personOrder = createPersonOrderCombo();


	/* ======================================================================
	 *                          Content sections
	 * ====================================================================== */

	private final JCheckBox notes = cb("notes");
	private final JCheckBox sources = cb("sources");
	private final JCheckBox media = cb("media");
	private final JCheckBox evidence = cb("evidence_qualifiers");
	private final JCheckBox contextResearch = cb("historic_context_research");
	private final JCheckBox culturalNorms = cb("cultural_norms");
	private final JCheckBox historicEvents = cb("historic_events");
	private final JCheckBox repositories = cb("repositories");
	private final JCheckBox originalSources = cb("include_original_sources");
	private final JCheckBox groupSourcesByKind = cb("group_sources_by_kind");


	/* ======================================================================
	 *                          Groups
	 * ====================================================================== */

	private final JCheckBox groups = cb("groups_and_memberships");
	private final JCheckBox groupMembers = cb("show_group_members");
	private final JCheckBox groupSubgroups = cb("show_subgroups");
	private final JCheckBox groupAttributes = cb("show_group_attributes");


	/* ======================================================================
	 *                          Diagnostics
	 * ====================================================================== */

	private final JCheckBox eventFull = cb("full_event_participants");
	private final JCheckBox coverageReport = cb("coverage_report");
	private final JCheckBox timeline = cb("chronological_timeline");
	private final JCheckBox lifespanComparison = cb("lifespan_comparison");


	/* ======================================================================
	 *                          Narrative style
	 * ====================================================================== */

	private final JComboBox<NumberingSystem> numbering = enumCombo(NumberingSystem.values(), "enum.numbering.");
	private final JCheckBox boldDirectAncestors = cb("bold_direct_ancestors");
	private final JCheckBox crossReferences = cb("cross_references");
	private final JComboBox<GivenNameStyle> givenNames = enumCombo(GivenNameStyle.values(), "enum.given_names.");
	private final JTextField unknownName = new JTextField(10);


	/* ======================================================================
	 *                          Placement of notes and sources
	 * ====================================================================== */

	private final JComboBox<TextPlacement> notesPlacement = enumCombo(TextPlacement.values(), "enum.text_placement.");
	private final JComboBox<TextPlacement> sourcesPlacement = enumCombo(TextPlacement.values(), "enum.text_placement.");
	private final JCheckBox researchNotes = cb("research_notes");
	private final JComboBox<StoryPlacement> stories = enumCombo(StoryPlacement.values(), "enum.story_placement.");
	private final JComboBox<CitationStyle> citationStyle = enumCombo(CitationStyle.values(), "enum.citation_style.");
	private final JComboBox<Integer> longTextLines = intCombo(new Integer[]{0, 1, 2, 3, 4, 5, 6, 8, 10, 15, 20, 30}, "text.report.long_text.never");
	private final JCheckBox principalSourcesOnly = cb("principal_sources_only");
	private final JCheckBox sourceLocator = cb("source_locator");


	/* ======================================================================
	 *                          Placement of the media
	 * ====================================================================== */

	private final JComboBox<MediaPlacement> mediaPlacement = enumCombo(MediaPlacement.values(), "enum.media_placement.");
	private final JComboBox<Integer> imagesPerPage = intCombo(new Integer[]{0, 1, 2, 3, 4, 6, 8, 9, 12}, "text.report.option.as_it_is");
	private final JComboBox<Integer> maxImageMegapixels = intCombo(new Integer[]{0, 1, 2, 3, 4, 5, 8, 12, 16}, "text.report.option.as_it_is");
	private final JComboBox<Integer> thumbnailSize = intCombo(new Integer[]{0, 100, 150, 200, 300, 400, 600}, "text.report.option.as_it_is");
	private final JComboBox<PortraitMode> portraitMode = enumCombo(PortraitMode.values(), "enum.portrait_mode.");
	private final JCheckBox portraitNameTitle = cb("portrait_name_title");
	private final JComboBox<ImageAlignment> portraitAlignment = enumCombo(ImageAlignment.values(), "enum.image_alignment.");


	/* ======================================================================
	 *                          Conflicts
	 * ====================================================================== */

	private final JComboBox<ConflictFilter> conflictFilter = enumCombo(ConflictFilter.values(), "enum.conflict_filter.");
	private final JComboBox<ConflictConfidence> conflictConfidence = enumCombo(ConflictConfidence.values(), "enum.conflict_confidence.");
	private final JComboBox<ConflictRecordType> conflictRecordType = enumCombo(ConflictRecordType.values(), "enum.conflict_record_type.");


	/* ======================================================================
	 *                          Identity hypotheses
	 * ====================================================================== */

	private final JComboBox<HypothesisFilter> hypothesisFilter = enumCombo(HypothesisFilter.values(), "enum.hypothesis_filter.");
	private final JComboBox<HypothesisRecordType> hypothesisRecordType = enumCombo(HypothesisRecordType.values(), "enum.hypothesis_record_type.");


	/* ======================================================================
	 *                          Surnames by Place
	 * ====================================================================== */

	private final JComboBox<SurnamePlaceLevel> surnamePlaceLevel = enumCombo(SurnamePlaceLevel.values(), "enum.surname_place_level.");
	private final JComboBox<SurnamePeriod> surnamePeriod = enumCombo(SurnamePeriod.values(), "enum.surname_period.");
	private final JCheckBox surnameAllNames = cb("surname_all_names");
	private final JCheckBox surnameSimilar = cb("surname_similar");


	/* ======================================================================
	 *                          Indexes
	 * ====================================================================== */

	private final JCheckBox idxIndividuals = cb("index_of_individuals");
	private final JCheckBox idxYears = cb("index_years");
	private final JCheckBox idxPlaces = cb("index_of_places");


	/* ======================================================================
	 *                          Style
	 * ====================================================================== */

	private final JComboBox<ReportDateFormat> dateFormat = createDateFormatCombo();
	private final JCheckBox descriptions = cb("include_descriptions");
	private final JCheckBox pictures = cb("include_pictures");


	/* ======================================================================
	 *                          Construction
	 * ====================================================================== */

	/**
	 * Builds a panel whose initial state mirrors the given configuration.
	 *
	 * @param initial the configuration to seed the panel with; must not be
	 *                {@code null}
	 */
	public ReportOptionsPanel(final ReportConfig initial){
		this(initial, option -> OptionState.EDITABLE);
	}

	/**
	 * Builds a panel that shows the options as the report uses them.
	 *
	 * @param initial	The configuration to seed the panel with; must not be {@code null}.
	 * @param states	What the report does with each option.
	 */
	public ReportOptionsPanel(final ReportConfig initial, final Function<ReportOption, OptionState> states){
		this(initial, states, FeatureVisibilityService.shared());
	}

	/**
	 * @param initial	The configuration to seed the panel with; must not be {@code null}.
	 * @param states	What the report does with each option.
	 * @param features	What tells the interface level of the user: the research and context options are offered from their level.
	 */
	ReportOptionsPanel(final ReportConfig initial, final Function<ReportOption, OptionState> states, final FeatureVisibilityService features){
		super(new MigLayout("ins 0,wrap 1,fillx", "[grow,fill]"));

		this.states = states;
		this.features = features;

		for(final JPanel group : new JPanel[]{privacyGroup(), narrativeGroup(), narrativeStyleGroup(), contentGroup(), textPlacementGroup(),
				mediaPlacementGroup(), groupsGroup(), conflictsGroup(), hypothesesGroup(), surnamesGroup(), diagnosticsGroup(), indexesGroup(), styleGroup()})
			if(group != null)
				add(group, "growx");

		applyInitial(initial);
	}


	@Override
	public Dimension getMinimumSize(){
		return new Dimension(0, super.getMinimumSize().height);
	}

	/**
	 * Puts the options of the configuration in the widgets (the ones that the report always applies stay on).
	 *
	 * @param config	The configuration to show.
	 */
	public void reset(final ReportConfig config){
		applyInitial(config);
	}

	/** Copies every field of {@code initial} into the corresponding widget. */
	private void applyInitial(final ReportConfig initial){
		privacyPolicy.setSelectedItem(initial.privacyPolicy());
		livingPrivacy.setSelectedItem(initial.livingPrivacy());
		livingPrivacy.setEnabled(initial.privacyPolicy() != PrivacyPolicy.SHOW_ALL);
		showPrivacyDetails.setSelected(initial.showPrivacyDetails());
		audit.setSelected(initial.audit());
		header.setSelected(initial.header());

		introduction.setSelected(initial.introduction());
		paternal.setSelected(initial.paternalAncestry());
		maternal.setSelected(initial.maternalAncestry());
		descendants.setSelected(initial.descendants());
		directRel.setSelected(initial.directRelations());
		indirectRel.setSelected(initial.indirectRelations());
		collaterals.setSelectedItem(initial.collateralScope());
		selectGenerations(initial.generations());
		selectInt(firstGeneration, initial.firstGeneration());
		generationOrder.setSelectedItem(initial.generationOrder());
		personOrder.setSelectedItem(initial.personOrder());

		notes.setSelected(initial.notes());
		sources.setSelected(initial.sources());
		media.setSelected(initial.media());
		evidence.setSelected(initial.evidence());
		contextResearch.setSelected(initial.contextAndResearch());
		culturalNorms.setSelected(initial.culturalNorms());
		historicEvents.setSelected(initial.historicEvents());
		repositories.setSelected(initial.repositories());
		originalSources.setSelected(initial.includeOriginalSources());
		groupSourcesByKind.setSelected(initial.groupSourcesByKind());

		groups.setSelected(initial.groups());
		groupMembers.setSelected(initial.groupMembers());
		groupSubgroups.setSelected(initial.groupSubgroups());
		groupAttributes.setSelected(initial.groupAttributes());

		eventFull.setSelected(initial.eventFullParticipants());
		coverageReport.setSelected(initial.coverageReport());
		timeline.setSelected(initial.timeline());
		lifespanComparison.setSelected(initial.lifespanComparison());

		numbering.setSelectedItem(initial.numbering());
		boldDirectAncestors.setSelected(initial.boldDirectAncestors());
		crossReferences.setSelected(initial.crossReferences());
		givenNames.setSelectedItem(initial.givenNames());
		unknownName.setText(initial.unknownName());

		notesPlacement.setSelectedItem(initial.notesPlacement());
		sourcesPlacement.setSelectedItem(initial.sourcesPlacement());
		stories.setSelectedItem(initial.stories());
		researchNotes.setSelected(initial.researchNotes());
		citationStyle.setSelectedItem(initial.citationStyle());
		selectInt(longTextLines, initial.longTextLines());
		principalSourcesOnly.setSelected(initial.principalSourcesOnly());
		sourceLocator.setSelected(initial.sourceLocator());

		mediaPlacement.setSelectedItem(initial.mediaPlacement());
		selectInt(imagesPerPage, initial.imagesPerPage());
		selectInt(maxImageMegapixels, initial.maxImageMegapixels());
		selectInt(thumbnailSize, initial.thumbnailSize());
		portraitMode.setSelectedItem(initial.portraitMode());
		portraitNameTitle.setSelected(initial.portraitNameTitle());
		portraitAlignment.setSelectedItem(initial.portraitAlignment());
		conflictFilter.setSelectedItem(initial.conflictFilter());
		conflictConfidence.setSelectedItem(initial.conflictConfidence());
		conflictRecordType.setSelectedItem(initial.conflictRecordType());
		hypothesisFilter.setSelectedItem(initial.hypothesisFilter());
		hypothesisRecordType.setSelectedItem(initial.hypothesisRecordType());
		surnamePlaceLevel.setSelectedItem(initial.surnamePlaceLevel());
		surnamePeriod.setSelectedItem(initial.surnamePeriod());
		surnameAllNames.setSelected(initial.surnameAllNames());
		surnameSimilar.setSelected(initial.surnameSimilar());

		idxIndividuals.setSelected(initial.indexIndividuals());
		idxYears.setSelected(initial.indexYears());
		idxPlaces.setSelected(initial.indexPlaces());

		dateFormat.setSelectedItem(initial.dateFormat());
		descriptions.setSelected(initial.includeDescriptions());
		pictures.setSelected(initial.includePictures());

		alwaysOn.forEach(box -> box.setSelected(true));
	}


	/* ======================================================================
	 *                          Read-back
	 * ====================================================================== */

	/**
	 * Reads the current widget state and returns a fresh configuration.
	 *
	 * @param selectedLanguage the selected language from external dialog
	 * @return the current configuration, never {@code null}
	 */
	public ReportConfig toConfig(final ReportLanguage selectedLanguage){
		final PrivacyPolicy policy = (PrivacyPolicy)privacyPolicy.getSelectedItem();
		final LivingPrivacy living = (LivingPrivacy)livingPrivacy.getSelectedItem();
		final ReportConfig defaults = ReportConfig.defaults();

		return new ReportConfig(
			selectedLanguage != null? selectedLanguage: defaults.language(),
			policy != null? policy: defaults.privacyPolicy(),
			living != null? living: defaults.livingPrivacy(),
			showPrivacyDetails.isSelected(),
			audit.isSelected(),
			header.isSelected(),
			introduction.isSelected(),
			paternal.isSelected(),
			maternal.isSelected(),
			descendants.isSelected(),
			directRel.isSelected(),
			indirectRel.isSelected(),
			(CollateralScope)collaterals.getSelectedItem(),
			(generations.getSelectedItem() instanceof final Integer count? count: 0),
			intOf(firstGeneration),
			(GenerationOrder)generationOrder.getSelectedItem(),
			(PersonOrder)personOrder.getSelectedItem(),
			(ReportDateFormat)dateFormat.getSelectedItem(),
			notes.isSelected(),
			sources.isSelected(),
			media.isSelected(),
			evidence.isSelected(),
			contextResearch.isSelected(),
			culturalNorms.isSelected(),
			groups.isSelected(),
			groupMembers.isSelected(),
			groupSubgroups.isSelected(),
			groupAttributes.isSelected(),
			historicEvents.isSelected(),
			repositories.isSelected(),
			originalSources.isSelected(),
			groupSourcesByKind.isSelected(),
			eventFull.isSelected(),
			coverageReport.isSelected(),
			timeline.isSelected(),
			lifespanComparison.isSelected(),
			idxIndividuals.isSelected(),
			idxPlaces.isSelected(),
			descriptions.isSelected(),
			pictures.isSelected(),
			(NumberingSystem)numbering.getSelectedItem(),
			boldDirectAncestors.isSelected(),
			crossReferences.isSelected(),
			(GivenNameStyle)givenNames.getSelectedItem(),
			unknownName.getText(),
			idxYears.isSelected(),
			(TextPlacement)notesPlacement.getSelectedItem(),
			(TextPlacement)sourcesPlacement.getSelectedItem(),
			intOf(longTextLines),
			principalSourcesOnly.isSelected(),
			sourceLocator.isSelected(),
			(MediaPlacement)mediaPlacement.getSelectedItem(),
			intOf(imagesPerPage),
			intOf(maxImageMegapixels),
			intOf(thumbnailSize),
			(PortraitMode)portraitMode.getSelectedItem(),
			portraitNameTitle.isSelected(),
			(ImageAlignment)portraitAlignment.getSelectedItem(),
			(ConflictFilter)conflictFilter.getSelectedItem(),
			(ConflictConfidence)conflictConfidence.getSelectedItem(),
			(ConflictRecordType)conflictRecordType.getSelectedItem(),
			(HypothesisFilter)hypothesisFilter.getSelectedItem(),
			(HypothesisRecordType)hypothesisRecordType.getSelectedItem(),
			(SurnamePlaceLevel)surnamePlaceLevel.getSelectedItem(),
			(SurnamePeriod)surnamePeriod.getSelectedItem(),
			surnameAllNames.isSelected(),
			surnameSimilar.isSelected(),
			(StoryPlacement)stories.getSelectedItem(),
			researchNotes.isSelected(),
			(CitationStyle)citationStyle.getSelectedItem());
	}

	private static int intOf(final JComboBox<Integer> combo){
		return (combo.getSelectedItem() instanceof final Integer value? value: 0);
	}


	/**
	 * A combo with the constants of an enumeration, written in the language of the user.
	 *
	 * @param values	The constants.
	 * @param keyPrefix	The prefix of the keys of the texts, that end with the lower case name of the constant.
	 */
	private static <E extends Enum<E>> JComboBox<E> enumCombo(final E[] values, final String keyPrefix){
		final JComboBox<E> combo = ComboBoxSearch.searchable(new JComboBox<>(values));
		combo.setRenderer(new DefaultListCellRenderer(){
			@Override
			public Component getListCellRendererComponent(final JList<?> list, final Object value, final int index,
					final boolean isSelected, final boolean cellHasFocus){
				final Object text = (value instanceof final Enum<?> constant
					? I18N.t(keyPrefix + constant.name().toLowerCase(Locale.ROOT)): value);
				return super.getListCellRendererComponent(list, text, index, isSelected, cellHasFocus);
			}
		});
		return combo;
	}

	/** A combo with numbers, the first (0) written with the text of the key ("As it is", "Off"). */
	private static JComboBox<Integer> intCombo(final Integer[] values, final String zeroKey){
		final JComboBox<Integer> combo = ComboBoxSearch.searchable(new JComboBox<>(new DefaultComboBoxModel<>(values)));
		combo.setRenderer(new DefaultListCellRenderer(){
			@Override
			public Component getListCellRendererComponent(final JList<?> list, final Object value, final int index,
					final boolean isSelected, final boolean cellHasFocus){
				final Object text = (Integer.valueOf(0).equals(value)? I18N.t(zeroKey): value);
				return super.getListCellRendererComponent(list, text, index, isSelected, cellHasFocus);
			}
		});
		return combo;
	}

	/** Selects the number, adding it to the list if the list does not have it (a value kept in the preferences). */
	private static void selectInt(final JComboBox<Integer> combo, final int value){
		final DefaultComboBoxModel<Integer> model = (DefaultComboBoxModel<Integer>)combo.getModel();
		if(model.getIndexOf(value) < 0){
			int position = 0;
			while(position < model.getSize() && model.getElementAt(position) < value)
				position ++;
			model.insertElementAt(value, position);
		}
		combo.setSelectedItem(value);
	}


	/** The orders of the persons of a book, by name ("alphabetical", "birth_date"), in the language of the user. */
	private static JComboBox<PersonOrder> createPersonOrderCombo(){
		final JComboBox<PersonOrder> combo = ComboBoxSearch.searchable(new JComboBox<>(PersonOrder.values()));
		combo.setRenderer(new DefaultListCellRenderer(){
			@Override
			public Component getListCellRendererComponent(final JList<?> list, final Object value, final int index,
					final boolean isSelected, final boolean cellHasFocus){
				final Object text = (value instanceof PersonOrder order? I18N.t("enum.person_order." + order.name().toLowerCase(Locale.ROOT)): value);
				return super.getListCellRendererComponent(list, text, index, isSelected, cellHasFocus);
			}
		});
		return combo;
	}

	/** The ways of writing the dates ("as recorded", "1 May 1888", ...), in the language of the user. */
	private static JComboBox<ReportDateFormat> createDateFormatCombo(){
		final JComboBox<ReportDateFormat> combo = ComboBoxSearch.searchable(new JComboBox<>(ReportDateFormat.values()));
		combo.setRenderer(new DefaultListCellRenderer(){
			@Override
			public Component getListCellRendererComponent(final JList<?> list, final Object value, final int index,
					final boolean isSelected, final boolean cellHasFocus){
				final Object text = (value instanceof ReportDateFormat format
					? I18N.t("enum.date_format." + format.name().toLowerCase(Locale.ROOT)): value);
				return super.getListCellRendererComponent(list, text, index, isSelected, cellHasFocus);
			}
		});
		return combo;
	}

	/** The numbers of generations to follow: all of them (0), or up to the number. */
	private static JComboBox<Integer> createGenerationsCombo(){
		final JComboBox<Integer> combo = ComboBoxSearch.searchable(new JComboBox<>(new Integer[]{0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 12, 15, 20}));
		combo.setRenderer(new DefaultListCellRenderer(){
			@Override
			public Component getListCellRendererComponent(final JList<?> list, final Object value, final int index,
					final boolean isSelected, final boolean cellHasFocus){
				final Object text = (Integer.valueOf(0).equals(value)? I18N.t("text.report.generations.all"): value);
				return super.getListCellRendererComponent(list, text, index, isSelected, cellHasFocus);
			}
		});
		return combo;
	}

	/** Selects the number of generations, adding it to the list if the list does not have it (a value kept in the preferences). */
	private void selectGenerations(final int count){
		final DefaultComboBoxModel<Integer> model = (DefaultComboBoxModel<Integer>)generations.getModel();
		if(model.getIndexOf(count) < 0){
			int position = 0;
			while(position < model.getSize() && model.getElementAt(position) < count)
				position ++;
			model.insertElementAt(count, position);
		}
		generations.setSelectedItem(count);
	}

	/** The collateral scopes by name ("none", "spouses", ...), in the language of the user. */
	private static JComboBox<CollateralScope> createCollateralCombo(){
		final JComboBox<CollateralScope> combo = ComboBoxSearch.searchable(new JComboBox<>(CollateralScope.values()));
		combo.setRenderer(new DefaultListCellRenderer(){
			@Override
			public Component getListCellRendererComponent(final JList<?> list, final Object value, final int index,
					final boolean isSelected, final boolean cellHasFocus){
				final Object text = (value instanceof CollateralScope scope
					? I18N.t("enum.collateral_scope." + scope.name().toLowerCase(Locale.ROOT)): value);
				return super.getListCellRendererComponent(list, text, index, isSelected, cellHasFocus);
			}
		});
		return combo;
	}

	/** The list of the privacy policies, shown with the same names as the View > Privacy menu. */
	private static JComboBox<PrivacyPolicy> createPrivacyPolicyCombo(){
		final JComboBox<PrivacyPolicy> combo = ComboBoxSearch.searchable(new JComboBox<>(PrivacyPolicy.values()));
		combo.setRenderer(new DefaultListCellRenderer(){
			@Override
			public Component getListCellRendererComponent(final JList<?> list, final Object value, final int index,
					final boolean isSelected, final boolean cellHasFocus){
				final Object text = (value instanceof PrivacyPolicy policy
					? I18N.t("menu.view.privacy." + policy.name().toLowerCase(Locale.ROOT)): value);
				return super.getListCellRendererComponent(list, text, index, isSelected, cellHasFocus);
			}
		});
		return combo;
	}


	/** What is done with the individuals that may be living ("hide everything", "name and role only", "show everything"). */
	private static JComboBox<LivingPrivacy> createLivingPrivacyCombo(){
		final JComboBox<LivingPrivacy> combo = ComboBoxSearch.searchable(new JComboBox<>(LivingPrivacy.values()));
		combo.setRenderer(new DefaultListCellRenderer(){
			@Override
			public Component getListCellRendererComponent(final JList<?> list, final Object value, final int index,
					final boolean isSelected, final boolean cellHasFocus){
				final Object text = (value instanceof LivingPrivacy living
					? I18N.t("enum.living_privacy." + living.name().toLowerCase(Locale.ROOT)): value);
				return super.getListCellRendererComponent(list, text, index, isSelected, cellHasFocus);
			}
		});
		combo.setToolTipText(I18N.t("tooltip.report.living_privacy", null));
		return combo;
	}

	/* ======================================================================
	 *                          Group builders
	 * ====================================================================== */

	private JPanel privacyGroup(){
		final JPanel p = singleColumn("tab.title.privacy");
		p.add(privacyPolicy, "growx");
		//the living persons have a meaning only when the policy hides something
		privacyPolicy.addActionListener(e -> livingPrivacy.setEnabled(privacyPolicy.getSelectedItem() != PrivacyPolicy.SHOW_ALL));
		final JLabel livingLabel = new JLabel(I18N.l("label.living_privacy"));
		livingLabel.setToolTipText(I18N.t("tooltip.report.living_privacy", null));
		p.add(livingLabel);
		p.add(livingPrivacy, "growx");
		addOption(p, ReportOption.SHOW_PRIVACY_DETAILS, showPrivacyDetails);
		addOption(p, ReportOption.AUDIT, audit);
		addOption(p, ReportOption.HEADER, header);
		return p;
	}


	/**
	 * Two-column group. Uses {@link GridLayout} so both columns have exactly
	 * the same width, regardless of the natural width of the labels.
	 */
	private JPanel narrativeGroup(){
		final JPanel p = twoColumns("border.narrative");
		addOption(p, ReportOption.INTRODUCTION, introduction);
		addOption(p, ReportOption.DESCENDANTS, descendants);
		addOption(p, ReportOption.PATERNAL_ANCESTRY, paternal);
		addOption(p, ReportOption.DIRECT_RELATIONS, directRel);
		addOption(p, ReportOption.MATERNAL_ANCESTRY, maternal);
		addOption(p, ReportOption.INDIRECT_RELATIONS, indirectRel);
		addCombo(p, ReportOption.COLLATERAL_SCOPE, "label.collaterals", "tooltip.report.collaterals", collaterals);
		addCombo(p, ReportOption.GENERATIONS, "label.generations", "tooltip.report.generations", generations);
		addCombo(p, ReportOption.FIRST_GENERATION, "label.first_generation", "tooltip.report.first_generation", firstGeneration);
		addCombo(p, ReportOption.GENERATION_ORDER, "label.generation_order", "tooltip.report.generation_order", generationOrder);
		addCombo(p, ReportOption.PERSON_ORDER, "label.person_order", "tooltip.report.person_order", personOrder);
		return nonEmpty(p);
	}


	private JPanel contentGroup(){
		final JPanel p = twoColumns("border.content_sections");
		addOption(p, ReportOption.NOTES, notes);
		addOption(p, ReportOption.RESEARCH_NOTES, researchNotes);
		addOption(p, ReportOption.CONTEXT_AND_RESEARCH, contextResearch);
		addOption(p, ReportOption.SOURCES, sources);
		addOption(p, ReportOption.CULTURAL_NORMS, culturalNorms);
		addOption(p, ReportOption.MEDIA, media);
		addOption(p, ReportOption.HISTORIC_EVENTS, historicEvents);
		addOption(p, ReportOption.EVIDENCE, evidence);
		addOption(p, ReportOption.REPOSITORIES, repositories);
		addOption(p, ReportOption.INCLUDE_ORIGINAL_SOURCES, originalSources);
		addOption(p, ReportOption.GROUP_SOURCES_BY_KIND, groupSourcesByKind);
		return nonEmpty(p);
	}


	private JPanel narrativeStyleGroup(){
		final JPanel p = twoColumns("border.narrative_style");
		addCombo(p, ReportOption.NUMBERING, "label.numbering", "tooltip.report.numbering", numbering);
		addOption(p, ReportOption.BOLD_DIRECT_ANCESTORS, boldDirectAncestors);
		addOption(p, ReportOption.CROSS_REFERENCES, crossReferences);
		addCombo(p, ReportOption.GIVEN_NAMES, "label.given_names", "tooltip.report.given_names", givenNames);
		addCombo(p, ReportOption.UNKNOWN_NAME, "label.unknown_name", "tooltip.report.unknown_name", unknownName);
		return nonEmpty(p);
	}


	private JPanel textPlacementGroup(){
		final JPanel p = twoColumns("border.text_placement");
		addCombo(p, ReportOption.NOTES_PLACEMENT, "label.notes_placement", "tooltip.report.notes_placement", notesPlacement);
		addCombo(p, ReportOption.SOURCES_PLACEMENT, "label.sources_placement", "tooltip.report.sources_placement", sourcesPlacement);
		addCombo(p, ReportOption.STORIES, "label.stories", "tooltip.report.stories", stories);
		addCombo(p, ReportOption.CITATION_STYLE, "label.citation_style", "tooltip.report.citation_style", citationStyle);
		addCombo(p, ReportOption.LONG_TEXT_LINES, "label.long_text_lines", "tooltip.report.long_text_lines", longTextLines);
		addOption(p, ReportOption.PRINCIPAL_SOURCES_ONLY, principalSourcesOnly);
		addOption(p, ReportOption.SOURCE_LOCATOR, sourceLocator);
		return nonEmpty(p);
	}


	private JPanel mediaPlacementGroup(){
		final JPanel p = twoColumns("border.media_placement");
		addCombo(p, ReportOption.MEDIA_PLACEMENT, "label.media_placement", "tooltip.report.media_placement", mediaPlacement);
		addCombo(p, ReportOption.IMAGES_PER_PAGE, "label.images_per_page", "tooltip.report.images_per_page", imagesPerPage);
		addCombo(p, ReportOption.MAX_IMAGE_MEGAPIXELS, "label.max_image_megapixels", "tooltip.report.max_image_megapixels", maxImageMegapixels);
		addCombo(p, ReportOption.THUMBNAIL_SIZE, "label.thumbnail_size", "tooltip.report.thumbnail_size", thumbnailSize);
		addCombo(p, ReportOption.PORTRAIT_MODE, "label.portrait_mode", "tooltip.report.portrait_mode", portraitMode);
		addOption(p, ReportOption.PORTRAIT_NAME_TITLE, portraitNameTitle);
		addCombo(p, ReportOption.PORTRAIT_ALIGNMENT, "label.portrait_alignment", "tooltip.report.portrait_alignment", portraitAlignment);
		return nonEmpty(p);
	}


	private JPanel groupsGroup(){
		final JPanel p = twoColumns("border.group_report");
		addOption(p, ReportOption.GROUPS, groups);
		addOption(p, ReportOption.GROUP_MEMBERS, groupMembers);
		addOption(p, ReportOption.GROUP_SUBGROUPS, groupSubgroups);
		addOption(p, ReportOption.GROUP_ATTRIBUTES, groupAttributes);
		return nonEmpty(p);
	}


	private JPanel conflictsGroup(){
		final JPanel p = twoColumns("border.conflict_report");
		addCombo(p, ReportOption.CONFLICT_FILTER, "label.conflict_filter", "tooltip.report.conflict_filter", conflictFilter);
		addCombo(p, ReportOption.CONFLICT_RECORD_TYPE, "label.conflict_record_type", "tooltip.report.conflict_record_type", conflictRecordType);
		addCombo(p, ReportOption.CONFLICT_CONFIDENCE, "label.conflict_confidence", "tooltip.report.conflict_confidence", conflictConfidence);
		return nonEmpty(p);
	}


	private JPanel hypothesesGroup(){
		final JPanel p = twoColumns("border.hypothesis_report");
		addCombo(p, ReportOption.HYPOTHESIS_FILTER, "label.hypothesis_filter", "tooltip.report.hypothesis_filter", hypothesisFilter);
		addCombo(p, ReportOption.HYPOTHESIS_RECORD_TYPE, "label.hypothesis_record_type", "tooltip.report.hypothesis_record_type", hypothesisRecordType);
		return nonEmpty(p);
	}


	private JPanel surnamesGroup(){
		final JPanel p = twoColumns("border.surname_report");
		addCombo(p, ReportOption.SURNAME_PLACE_LEVEL, "label.surname_place_level", "tooltip.report.surname_place_level", surnamePlaceLevel);
		addCombo(p, ReportOption.SURNAME_PERIOD, "label.surname_period", "tooltip.report.surname_period", surnamePeriod);
		addOption(p, ReportOption.SURNAME_ALL_NAMES, surnameAllNames);
		addOption(p, ReportOption.SURNAME_SIMILAR, surnameSimilar);
		return nonEmpty(p);
	}


	private JPanel diagnosticsGroup(){
		final JPanel p = twoColumns("border.diagnostics");
		addOption(p, ReportOption.EVENT_FULL_PARTICIPANTS, eventFull);
		addOption(p, ReportOption.COVERAGE_REPORT, coverageReport);
		addOption(p, ReportOption.TIMELINE, timeline);
		addOption(p, ReportOption.LIFESPAN_COMPARISON, lifespanComparison);
		return nonEmpty(p);
	}


	private JPanel indexesGroup(){
		final JPanel p = singleColumn("border.indexes");
		addOption(p, ReportOption.INDEX_INDIVIDUALS, idxIndividuals);
		addOption(p, ReportOption.INDEX_YEARS, idxYears);
		addOption(p, ReportOption.INDEX_PLACES, idxPlaces);
		return nonEmpty(p);
	}


	private JPanel styleGroup(){
		final JPanel p = singleColumn("border.style");
		addCombo(p, ReportOption.DATE_FORMAT, "label.date_format", "tooltip.report.date_format", dateFormat);
		addOption(p, ReportOption.INCLUDE_DESCRIPTIONS, descriptions);
		addOption(p, ReportOption.INCLUDE_PICTURES, pictures);
		return nonEmpty(p);
	}


	/** @return the lowest interface level at which the option is offered (the research and the context contents of a report, the stories). */
	static UxLevel minimumLevel(final ReportOption option){
		return switch(option){
			case CONTEXT_AND_RESEARCH, RESEARCH_NOTES, STORIES, CITATION_STYLE -> UxLevel.STANDARD;
			case CULTURAL_NORMS, HISTORIC_EVENTS, EVIDENCE -> UxLevel.ADVANCED;
			default -> UxLevel.BASIC;
		};
	}

	private void addOption(final JPanel group, final ReportOption option, final JCheckBox box){
		if(!features.isVisible(minimumLevel(option)))
			return;

		switch(states.apply(option)){
			case HIDDEN -> {
				return;
			}
			case ALWAYS_ON -> {
				box.setEnabled(false);
				box.setToolTipText(I18N.t("tooltip.report.always_included"));
				alwaysOn.add(box);
			}
			case EDITABLE -> {
			}
		}
		group.add(box);
	}

	/** Adds a label and a combo, still inside the grid, on a row of their own. */
	private void addCombo(final JPanel group, final ReportOption option, final String labelKey, final String tooltipKey,
			final JComponent combo){
		if(states.apply(option) == OptionState.HIDDEN || !features.isVisible(minimumLevel(option)))
			return;

		if(group.getComponentCount() % 2 != 0)
			group.add(new JLabel());
		final JLabel label = new JLabel(I18N.l(labelKey));
		label.setToolTipText(I18N.t(tooltipKey, null));
		combo.setToolTipText(I18N.t(tooltipKey, null));
		//(the width is the one of the column, not the one of the longest item)
		combo.setMinimumSize(new Dimension(0, combo.getMinimumSize().height));
		combo.setPreferredSize(new Dimension(0, combo.getPreferredSize().height));
		group.add(label);
		group.add(combo);
	}

	/** A group that can be narrower than its widest text (the dialog follows the width of the window, a text that does not fit is cut). */
	private static JPanel shrinkable(final LayoutManager layout){
		return new JPanel(layout){
			@Override
			public Dimension getMinimumSize(){
				return new Dimension(0, super.getMinimumSize().height);
			}
		};
	}

	private static JPanel nonEmpty(final JPanel group){
		return (group.getComponentCount() > 0? group: null);
	}

	private static JPanel twoColumns(final String titleKey){
		final JPanel p = shrinkable(new GridLayout(0, 2, 12, 2));
		p.setBorder(BorderFactory.createTitledBorder(I18N.t(titleKey)));
		return p;
	}

	private static JPanel singleColumn(final String titleKey){
		final JPanel p = shrinkable(new MigLayout("ins 4 8 8 8,wrap 1,fillx", "[grow,fill]", "[]2[]2[]2[]"));
		p.setBorder(BorderFactory.createTitledBorder(I18N.t(titleKey)));
		return p;
	}


	/* ======================================================================
	 *                          Helpers
	 * ====================================================================== */

	private static JCheckBox cb(final String key){
		final JCheckBox box = new JCheckBox(I18N.t("checkbox.report." + key));
		box.setToolTipText(I18N.t("tooltip.report." + key, null));
		return box;
	}

}
