package com.novaco.luxapi.testing

import com.novaco.luxapi.commons.gui.GuiBuilder

/**
 * Builds a [FakeGui].
 */
class FakeGuiBuilder : GuiBuilder() {

    override fun build(): FakeGui = finish(FakeGui(title, rows, items))
}
