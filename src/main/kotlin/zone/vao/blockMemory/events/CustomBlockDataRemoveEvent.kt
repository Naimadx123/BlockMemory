package zone.vao.blockMemory.events

import org.bukkit.block.Block
import org.bukkit.event.Event
import org.bukkit.plugin.Plugin

class CustomBlockDataRemoveEvent(
    plugin: Plugin,
    block: Block,
    bukkitEvent: Event
) : CustomBlockDataEvent(plugin, block, bukkitEvent)
