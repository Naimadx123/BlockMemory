package zone.vao.blockMemory

import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.block.Block
import org.bukkit.block.BlockState
import org.bukkit.block.PistonMoveReaction
import org.bukkit.event.Event
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.block.BlockBreakEvent
import org.bukkit.event.block.BlockExplodeEvent
import org.bukkit.event.block.BlockFadeEvent
import org.bukkit.event.block.BlockFertilizeEvent
import org.bukkit.event.block.BlockPistonEvent
import org.bukkit.event.block.BlockPistonExtendEvent
import org.bukkit.event.block.BlockPistonRetractEvent
import org.bukkit.event.block.BlockPlaceEvent
import org.bukkit.event.entity.EntityChangeBlockEvent
import org.bukkit.event.entity.EntityExplodeEvent
import org.bukkit.event.world.StructureGrowEvent
import org.bukkit.plugin.Plugin
import zone.vao.blockMemory.events.CustomBlockDataMoveEvent
import zone.vao.blockMemory.events.CustomBlockDataRemoveEvent
import java.util.LinkedHashMap

class BlockDataListener(private val plugin: Plugin) : Listener {

    private val hasData: (Block) -> Boolean = { CustomBlockData.hasCustomBlockData(it, plugin) }

    private fun getCbd(event: org.bukkit.event.block.BlockEvent) = getCbd(event.block)
    private fun getCbd(block: Block) = CustomBlockData(block, plugin)

    private fun callAndRemove(blockEvent: org.bukkit.event.block.BlockEvent) {
        if (callEvent(blockEvent)) getCbd(blockEvent).clear()
    }

    private fun callEvent(blockEvent: org.bukkit.event.block.BlockEvent) = callEvent(blockEvent.block, blockEvent)

    private fun callEvent(block: Block, bukkitEvent: Event): Boolean {
        if (!CustomBlockData.hasCustomBlockData(block, plugin) || CustomBlockData.isProtected(block, plugin)) return false
        val cbdEvent = CustomBlockDataRemoveEvent(plugin, block, bukkitEvent)
        Bukkit.getPluginManager().callEvent(cbdEvent)
        return !cbdEvent.isCancelled
    }

    private fun callAndRemoveBlockStateList(blockStates: List<BlockState>, bukkitEvent: Event) {
        blockStates.map { it.block }.filter(hasData).forEach { callAndRemove(it, bukkitEvent) }
    }

    private fun callAndRemoveBlockList(blocks: List<Block>, bukkitEvent: Event) {
        blocks.filter(hasData).forEach { callAndRemove(it, bukkitEvent) }
    }

    private fun callAndRemove(block: Block, bukkitEvent: Event) {
        if (callEvent(block, bukkitEvent)) getCbd(block).clear()
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onBreak(event: BlockBreakEvent) {
        callAndRemove(event)
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onPlace(event: BlockPlaceEvent) {
        if (!CustomBlockData.isDirty(event.block)) callAndRemove(event)
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onEntity(event: EntityChangeBlockEvent) {
        if (event.to != event.block.type) callAndRemove(event.block, event)
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onExplode(event: BlockExplodeEvent) {
        callAndRemoveBlockList(event.blockList(), event)
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onExplode(event: EntityExplodeEvent) {
        callAndRemoveBlockList(event.blockList(), event)
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onFade(event: BlockFadeEvent) {
        if (event.block.type == Material.FIRE) return
        if (event.newState.type != event.block.type) callAndRemove(event)
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onStructure(event: StructureGrowEvent) {
        callAndRemoveBlockStateList(event.blocks, event)
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onFertilize(event: BlockFertilizeEvent) {
        callAndRemoveBlockStateList(event.blocks, event)
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onPiston(event: BlockPistonExtendEvent) {
        onPiston(event.blocks, event)
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onPiston(event: BlockPistonRetractEvent) {
        onPiston(event.blocks, event)
    }

    private fun onPiston(blocks: List<Block>, bukkitEvent: BlockPistonEvent) {
        val map = LinkedHashMap<Block, CustomBlockData>()
        val direction = bukkitEvent.direction
        blocks.filter(hasData).forEach { block ->
            val cbd = CustomBlockData(block, plugin)
            if (cbd.isEmpty || cbd.isProtected()) return@forEach
            val reaction = block.pistonMoveReaction
            if (reaction == PistonMoveReaction.BREAK) {
                callAndRemove(block, bukkitEvent)
                return@forEach
            }
            val destinationBlock = block.getRelative(direction)
            val moveEvent = CustomBlockDataMoveEvent(plugin, block, destinationBlock, bukkitEvent)
            Bukkit.getPluginManager().callEvent(moveEvent)
            if (moveEvent.isCancelled) return@forEach
            map[destinationBlock] = cbd
        }
        reverse(map).forEach { (block, cbd) ->
            cbd.copyTo(block, plugin)
            cbd.clear()
        }
    }

    private fun <K, V> reverse(map: Map<K, V>): Map<K, V> {
        val keys = map.keys.toList().asReversed()
        val out = LinkedHashMap<K, V>()
        for (k in keys) out[k] = map[k]!!
        return out
    }
}
