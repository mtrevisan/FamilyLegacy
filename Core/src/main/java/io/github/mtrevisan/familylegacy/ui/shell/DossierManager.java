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
package io.github.mtrevisan.familylegacy.ui.shell;

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.ui.components.projections.dossier.GroupDossierPanel;
import io.github.mtrevisan.familylegacy.ui.components.projections.dossier.IndividualDossierPanel;
import io.github.mtrevisan.familylegacy.ui.handlers.GroupHandler;

import javax.swing.JComponent;
import javax.swing.JSplitPane;
import java.util.function.Consumer;


/**
 * Manages individual and group dossier panels and coordinates their display inside the split pane.
 */
public final class DossierManager{

	private final JSplitPane splitPane;
	private final int defaultDividerLocation;

	private IndividualDossierPanel individualDossier;
	private GroupDossierPanel groupDossier;
	private JComponent currentDossier;
	private boolean sidebarVisible = true;
	/** What is done after a record was edited from a dossier (the views must show it). */
	private Runnable onRecordEdited = () -> {};
	/** Shows an individual in the views (the names of the relatives in the dossier are links). */
	private Consumer<String> onNavigate = id -> {};


	public DossierManager(final JSplitPane splitPane, final FLEFModel model, final int defaultDividerLocation){
		this.splitPane = splitPane;
		this.defaultDividerLocation = defaultDividerLocation;

		rebuild(model);
	}

	public void setOnRecordEdited(final Runnable onRecordEdited){
		this.onRecordEdited = onRecordEdited;
		individualDossier.setOnRecordEdited(onRecordEdited);
		groupDossier.setOnRecordEdited(onRecordEdited);
	}

	public void setOnNavigate(final Consumer<String> onNavigate){
		this.onNavigate = onNavigate;
		individualDossier.setOnNavigate(onNavigate);
	}

	public void rebuild(final FLEFModel model){
		this.individualDossier = new IndividualDossierPanel(model);
		this.groupDossier = new GroupDossierPanel(model);
		individualDossier.setOnRecordEdited(onRecordEdited);
		individualDossier.setOnNavigate(onNavigate);
		groupDossier.setOnRecordEdited(onRecordEdited);
		this.currentDossier = individualDossier;

		if(sidebarVisible){
			splitPane.setRightComponent(currentDossier);
			splitPane.setDividerLocation(defaultDividerLocation);
		}
	}

	public void syncDossier(final String rootId, final FLEFModel model){
		if(rootId == null)
			return;

		final FLEFRecord record = model.getRecordById(rootId);
		if(GroupHandler.isOfType(record))
			showGroupDossier(rootId);
		else
			showIndividualDossier(rootId);
	}

	public void showIndividualDossier(final String individualId){
		individualDossier.setIndividual(individualId);
		swapDossier(individualDossier);
	}

	public void showGroupDossier(final String groupId){
		groupDossier.setGroup(groupId);
		swapDossier(groupDossier);
	}

	private void swapDossier(final JComponent target){
		if(target == currentDossier)
			return;

		currentDossier = target;
		if(sidebarVisible){
			final int divider = splitPane.getDividerLocation();
			splitPane.setRightComponent(target);
			splitPane.setDividerLocation(divider);
		}
	}

	public boolean isSidebarVisible(){
		return sidebarVisible;
	}

	public void setSidebarVisible(final boolean visible){
		this.sidebarVisible = visible;
		if(visible){
			splitPane.setRightComponent(currentDossier);
			splitPane.setDividerLocation(defaultDividerLocation);
		}
		else
			splitPane.setRightComponent(null);
		splitPane.revalidate();
	}

}
