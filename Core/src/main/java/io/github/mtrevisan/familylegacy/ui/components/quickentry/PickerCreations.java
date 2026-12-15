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
package io.github.mtrevisan.familylegacy.ui.components.quickentry;

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;

import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;


/**
 * The records that the pickers of a dialog made while the dialog was open. A picker (the right button on a field that holds a reference)
 * can make a new record, and it makes it in the model at once; if the dialog that asked for it is then cancelled, or another record is
 * chosen, that record would stay in the file with nothing referring to it. A dialog asks its pickers through {@link #watch}, and when it
 * closes it gives {@link #discardExcept} the ones it did use: the others are taken away again (and so is what they were made with: a
 * place made with its parent).
 * <p>
 * The model is changed and restored inside the dialog, which is modal: no step of the history sees the records.
 */
final class PickerCreations{

	private final FLEFModel model;
	private final Set<String> created = new LinkedHashSet<>();


	PickerCreations(final FLEFModel model){
		this.model = model;
	}


	/** Runs a picker, and remembers the records that it made. */
	void watch(final Runnable picker){
		final Set<String> before = new HashSet<>();
		for(final FLEFRecord record : model.getRecords())
			before.add(record.getId());
		final long stamp = model.modificationStamp();

		picker.run();

		//(a picker that changed nothing, the usual case, does not cost a second scan of the file)
		if(model.modificationStamp() == stamp)
			return;

		for(final FLEFRecord record : model.getRecords())
			if(!before.contains(record.getId()))
				created.add(record.getId());
	}

	/** @return	Whether a picker made records that are still in the model. */
	boolean hasCreated(){
		return !created.isEmpty();
	}

	/**
	 * Takes away the records that the pickers made, except the ones given, the ones that a record of the file (that no picker made) refers
	 * to (the dialog has used them), and the ones that those refer to.
	 *
	 * @param keptIds	The ids of the records that the dialog uses (the ones that were not made by a picker are not touched).
	 */
	void discardExcept(final Collection<String> keptIds){
		if(created.isEmpty())
			return;

		//what a kept record refers to, among the records that were made, stays with it
		final Set<String> kept = new HashSet<>();
		final Deque<String> queue = new ArrayDeque<>();
		for(final String id : keptIds)
			if(id != null && created.contains(id) && kept.add(id))
				queue.add(id);
		//a record that the others refer to has been used
		for(final FLEFRecord record : model.getRecords())
			if(!created.contains(record.getId()))
				collectReferences(record, kept, queue);
		while(!queue.isEmpty()){
			final FLEFRecord record = model.getRecordById(queue.poll());
			if(record != null)
				collectReferences(record, kept, queue);
		}

		for(final String id : List.copyOf(created))
			if(!kept.contains(id) && model.getRecordById(id) != null)
				model.removeRecord(id);
		created.clear();
	}

	private void collectReferences(final FLEFRecord node, final Set<String> kept, final Deque<String> queue){
		final String value = node.getValue();
		if(value != null && created.contains(value) && kept.add(value))
			queue.add(value);
		for(final FLEFRecord child : node.getChildren())
			collectReferences(child, kept, queue);
	}

}
