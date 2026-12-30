package com.novaco.luxapi.testing

import com.novaco.luxapi.commons.gui.PaginatedGuiBuilder

/**
 * Builds a [FakeGui] with several pages.
 */
class FakePaginatedGuiBuilder : PaginatedGuiBuilder() {

    override fun build(): FakeGui = finish(FakeGui(title, rows, items, contentPanes()))
}
