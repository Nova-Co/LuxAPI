# GUIs

[All guides](../README.md#guides)

```kotlin
gui("Shop", rows = 6) {
    border(item("black_stained_glass_pane"))
    pane(x = 1, y = 1, width = 7, height = 4) {
        pages(products) { product ->
            item(product.icon, product.name) { event -> buy(event.player, product) }.singleClick()
        }
    }
    nextButton(53, item("arrow", "Next"))
    previousButton(45, item("arrow", "Previous"))
    onClose { player -> save(player) }
}.open(player)
```

Ready-made screens:

```kotlin
GuiScreens.confirm(player, "Sell this Pokémon?", onCancel = { menu.open(it) }) { sell(it) }

GuiScreens.number(player, "How many?", initial = 1, range = 1..64) { buyer, amount -> buy(buyer, amount) }

GuiScreens.selectOne(player, "Choose a warp", warps, { item("ender_pearl", it.name) }) { traveller, warp ->
    warp.teleport(traveller)
}
```

<details>
<summary><b>Details: slots, pages, click protection</b></summary>

- Slots count from 0, left to right and top to bottom. A `pane` has its own coordinates and can hold more panes. A pane with `pages` cannot overlap another one with `pages`.
- Pages belong to each viewer, and the next and previous buttons work by themselves. The list passed to `pages` is read again on every page change and `refresh(player)`.
- To move between GUIs, call `open` on the next one without closing the current one. The cursor stays where it is.
- `onClose` runs once per viewer. You may open another GUI from it; it appears on the next tick.
- Items stay in the GUI unless a click handler sets `event.isCancelled = false`.
- `confirm`, `selectOne`, `selectMany`, `number` and `toggle` count an unanswered question as cancelling. Pass a `ScreenButtons` to translate or restyle their buttons.
- `LuxAPI.createMenu()` and `LuxAPI.createPaginatedMenu()` return the plain builders for chained calls.

| Call | Effect |
|---|---|
| `.cooldown(1000)` | Ignores more clicks from the same player for 1000 ms |
| `.singleClick()` | Runs once per player until they open the GUI again |
| `.async()` | Runs the handler off the main thread |

</details>
