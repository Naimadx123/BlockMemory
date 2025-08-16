package zone.vao.blockMemory.events

import org.bukkit.block.Block
import org.bukkit.event.Event
import org.bukkit.plugin.Plugin

class CustomBlockDataMoveEvent(
    plugin: Plugin,
    blockFrom: Block,
    val blockTo: Block,
    bukkitEvent: Event
) : CustomBlockDataEvent(plugin, blockFrom, bukkitEvent)
