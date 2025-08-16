package zone.vao.blockMemory.events

import org.bukkit.block.Block
import org.bukkit.event.Cancellable
import org.bukkit.event.Event
import org.bukkit.event.HandlerList
import org.bukkit.event.block.BlockBreakEvent
import org.bukkit.event.block.BlockBurnEvent
import org.bukkit.event.block.BlockExplodeEvent
import org.bukkit.event.block.BlockFadeEvent
import org.bukkit.event.block.BlockFertilizeEvent
import org.bukkit.event.block.BlockMultiPlaceEvent
import org.bukkit.event.block.BlockPistonExtendEvent
import org.bukkit.event.block.BlockPistonRetractEvent
import org.bukkit.event.block.BlockPlaceEvent
import org.bukkit.event.block.LeavesDecayEvent
import org.bukkit.event.entity.EntityChangeBlockEvent
import org.bukkit.event.entity.EntityExplodeEvent
import org.bukkit.event.world.StructureGrowEvent
import org.bukkit.plugin.Plugin
import zone.vao.blockMemory.CustomBlockData

open class CustomBlockDataEvent protected constructor(
    val plugin: Plugin,
    val block: Block,
    val bukkitEvent: Event
) : Event(), Cancellable {

    val customBlockData: CustomBlockData = CustomBlockData(block, plugin)

    private var cancelled = false

    fun getBlock(): Block = block

    fun getBukkitEvent(): Event = bukkitEvent

    fun getCustomBlockData(): CustomBlockData = customBlockData

    override fun isCancelled(): Boolean = cancelled

    override fun setCancelled(cancel: Boolean) {
        cancelled = cancel
    }

    fun getReason(): Reason {
        for (reason in Reason.values()) {
            if (reason == Reason.UNKNOWN) continue
            if (reason.eventClasses.any { it == bukkitEvent.javaClass }) return reason
        }
        return Reason.UNKNOWN
    }

    override fun getHandlers(): HandlerList = HANDLERS

    companion object {
        private val HANDLERS = HandlerList()
        @JvmStatic
        fun getHandlerList(): HandlerList = HANDLERS
    }

    enum class Reason(vararg classes: Class<out Event>?) {
        BLOCK_BREAK(BlockBreakEvent::class.java),
        BLOCK_PLACE(BlockPlaceEvent::class.java, BlockMultiPlaceEvent::class.java),
        EXPLOSION(EntityExplodeEvent::class.java, BlockExplodeEvent::class.java),
        PISTON(BlockPistonExtendEvent::class.java, BlockPistonRetractEvent::class.java),
        BURN(BlockBurnEvent::class.java),
        ENTITY_CHANGE_BLOCK(EntityChangeBlockEvent::class.java),
        FADE(BlockFadeEvent::class.java),
        STRUCTURE_GROW(StructureGrowEvent::class.java),
        FERTILIZE(BlockFertilizeEvent::class.java),
        @Deprecated("Draft API")
        LEAVES_DECAY(LeavesDecayEvent::class.java),
        UNKNOWN(null);

        val eventClasses: List<Class<out Event>> = classes.filterNotNull()

        fun getApplicableEvents(): List<Class<out Event>> = eventClasses
    }
}
