package zone.vao.blockMemory

import org.bukkit.Bukkit
import org.bukkit.Chunk
import org.bukkit.NamespacedKey
import org.bukkit.World
import org.bukkit.block.Block
import org.bukkit.persistence.PersistentDataAdapterContext
import org.bukkit.persistence.PersistentDataContainer
import org.bukkit.persistence.PersistentDataType
import org.bukkit.plugin.Plugin
import org.bukkit.plugin.java.JavaPlugin
import org.bukkit.util.BlockVector
import java.io.IOException
import java.util.AbstractMap
import java.util.UUID
import java.util.regex.Pattern

class CustomBlockData(block: Block, plugin: Plugin) : PersistentDataContainer {
    private val pdc: PersistentDataContainer = getPersistentDataContainer()
    private val chunk: Chunk = block.chunk
    private val key: NamespacedKey = getKey(plugin, block)
    private val blockEntry = getBlockEntry(block)
    private val plugin: Plugin = plugin

    @Deprecated("Use CustomBlockData(Block, Plugin) instead.")
    constructor(block: Block, namespace: String) : this(block, JavaPlugin.getProvidingPlugin(CustomBlockData::class.java)) {
        @Suppress("DEPRECATION")
        val k = NamespacedKey(namespace, getKey(block))
        key.apply { }
    }

    fun getBlock(): Block? {
        val world = Bukkit.getWorld(blockEntry.key) ?: return null
        val v = blockEntry.value
        return world.getBlockAt(v.blockX, v.blockY, v.blockZ)
    }

    private fun getPersistentDataContainer(): PersistentDataContainer {
        val chunkPDC = chunk.persistentDataContainer
        val blockPDC = chunkPDC.get(key, PersistentDataType.TAG_CONTAINER)
        return blockPDC ?: chunkPDC.adapterContext.newPersistentDataContainer()
    }

    fun isProtected(): Boolean = has(PERSISTENCE_KEY, DataType.BOOLEAN)

    fun setProtected(isProtected: Boolean) {
        if (isProtected) {
            set(PERSISTENCE_KEY, DataType.BOOLEAN, true)
        } else {
            remove(PERSISTENCE_KEY)
        }
    }

    fun clear() {
        pdc.keys.forEach { pdc.remove(it) }
        save()
    }

    private fun save() {
        setDirty(plugin, blockEntry)
        if (pdc.isEmpty) {
            chunk.persistentDataContainer.remove(key)
        } else {
            chunk.persistentDataContainer.set(key, PersistentDataType.TAG_CONTAINER, pdc)
        }
    }

    @Suppress("UNCHECKED_CAST")
    fun copyTo(block: Block, plugin: Plugin) {
        val newCbd = CustomBlockData(block, plugin)
        keys.forEach { k ->
            val dataType = getDataType(this, k) as PersistentDataType<Any, Any>?
            if (dataType != null) {
                newCbd.set(k, dataType, get(k, dataType) as Any)
            }
        }
    }

    override fun <T : Any, Z : Any> set(namespacedKey: NamespacedKey, persistentDataType: PersistentDataType<T, Z>, z: Z) {
        pdc.set(namespacedKey, persistentDataType, z)
        save()
    }

    override fun <T : Any, Z : Any> has(namespacedKey: NamespacedKey, persistentDataType: PersistentDataType<T, Z>): Boolean =
        pdc.has(namespacedKey, persistentDataType)

    override fun has(namespacedKey: NamespacedKey): Boolean {
        for (type in PRIMITIVE_DATA_TYPES) if (pdc.has(namespacedKey, type)) return true
        return false
    }

    override fun <T : Any, Z : Any> get(namespacedKey: NamespacedKey, persistentDataType: PersistentDataType<T, Z>): Z? =
        pdc.get(namespacedKey, persistentDataType)

    override fun <T : Any, Z : Any> getOrDefault(
        namespacedKey: NamespacedKey,
        persistentDataType: PersistentDataType<T, Z>,
        z: Z
    ): Z = pdc.getOrDefault(namespacedKey, persistentDataType, z)

    override fun getKeys(): MutableSet<NamespacedKey> = pdc.keys

    override fun remove(namespacedKey: NamespacedKey) {
        pdc.remove(namespacedKey)
        save()
    }

    override fun isEmpty(): Boolean = pdc.isEmpty

    override fun copyTo(p0: PersistentDataContainer, p1: Boolean) {
        this.pdc.copyTo(p0, p1)
    }

    override fun getAdapterContext(): PersistentDataAdapterContext = pdc.adapterContext

    @Deprecated("Paper-only")
    @PaperOnly
    @Throws(IOException::class)
    override fun serializeToBytes(): ByteArray = pdc.serializeToBytes()

    @Deprecated("Paper-only")
    @PaperOnly
    @Throws(IOException::class)
    override fun readFromBytes(bytes: ByteArray, clear: Boolean) {
        pdc.readFromBytes(bytes, clear)
    }

    @Deprecated("Paper-only")
    @PaperOnly
    @Throws(IOException::class)
    override fun readFromBytes(bytes: ByteArray) {
        pdc.readFromBytes(bytes)
    }

    fun getDataType(key: NamespacedKey): PersistentDataType<*, *>? = getDataType(this, key)

    companion object {
        private val DEFAULT_PACKAGE = charArrayOf(
            'c','o','m','.','j','e','f','f','_','m','e','d','i','a','.','c','u','s','t','o','m','b','l','o','c','k','d','a','t','a'
        )
        private val DIRTY_BLOCKS: MutableSet<Map.Entry<UUID, BlockVector>> = HashSet()
        private val PRIMITIVE_DATA_TYPES = arrayOf(
            PersistentDataType.BYTE,
            PersistentDataType.SHORT,
            PersistentDataType.INTEGER,
            PersistentDataType.LONG,
            PersistentDataType.FLOAT,
            PersistentDataType.DOUBLE,
            PersistentDataType.STRING,
            PersistentDataType.BYTE_ARRAY,
            PersistentDataType.INTEGER_ARRAY,
            PersistentDataType.LONG_ARRAY,
            PersistentDataType.TAG_CONTAINER_ARRAY,
            PersistentDataType.TAG_CONTAINER
        )
        private val PERSISTENCE_KEY: NamespacedKey =
            requireNotNull(NamespacedKey.fromString("customblockdata:protected")) { "Could not create persistence NamespacedKey" }
        private val KEY_REGEX: Pattern = Pattern.compile("^x(\\d+)y(-?\\d+)z(\\d+)$")
        private const val CHUNK_MIN_XZ = 0
        private const val CHUNK_MAX_XZ = (2 shl 3) - 1
        private val HAS_MIN_HEIGHT_METHOD: Boolean
        private val onFolia: Boolean

        init {
            checkRelocation()
            onFolia = try {
                Class.forName("io.papermc.paper.threadedregions.RegionizedServer")
                true
            } catch (_: ClassNotFoundException) {
                false
            }
        }

        init {
            var tmp = false
            try {
                World::class.java.getMethod("getMinHeight")
                tmp = true
            } catch (_: ReflectiveOperationException) {
            }
            HAS_MIN_HEIGHT_METHOD = tmp
        }

        private fun checkRelocation() {
            if (CustomBlockData::class.java.`package`.name == String(DEFAULT_PACKAGE)) {
                try {
                    val plugin = JavaPlugin.getProvidingPlugin(CustomBlockData::class.java)
                    plugin.logger.warning(
                        "Nag author(s) ${plugin.description.authors.joinToString(", ")} of plugin ${plugin.name} for not relocating the CustomBlockData package."
                    )
                } catch (_: IllegalArgumentException) {
                }
            }
        }

        private fun getBlockEntry(block: Block): Map.Entry<UUID, BlockVector> {
            val uuid = block.world.uid
            val vec = BlockVector(block.x, block.y, block.z)
            return AbstractMap.SimpleEntry(uuid, vec)
        }

        fun isDirty(block: Block): Boolean = DIRTY_BLOCKS.contains(getBlockEntry(block))

        fun setDirty(plugin: Plugin, blockEntry: Map.Entry<UUID, BlockVector>) {
            if (!plugin.isEnabled) return
            DIRTY_BLOCKS.add(blockEntry)
            if (onFolia) {
                Bukkit.getServer().globalRegionScheduler.runDelayed(plugin, { _ ->
                    DIRTY_BLOCKS.remove(blockEntry)
                }, 1L)
            } else {
                Bukkit.getScheduler().runTask(plugin, Runnable {
                    DIRTY_BLOCKS.remove(blockEntry)
                })
            }
        }

        private fun getKey(plugin: Plugin, block: Block): NamespacedKey =
            NamespacedKey(plugin, getKey(block))

        fun getKey(block: Block): String {
            val x = block.x and 0x000F
            val y = block.y
            val z = block.z and 0x000F
            return "x${x}y${y}z${z}"
        }

        fun getBlockFromKey(key: NamespacedKey, chunk: Chunk): Block? {
            val m = KEY_REGEX.matcher(key.key)
            if (!m.matches()) return null
            val x = m.group(1).toInt()
            val y = m.group(2).toInt()
            val z = m.group(3).toInt()
            if ((x < CHUNK_MIN_XZ || x > CHUNK_MAX_XZ) || (z < CHUNK_MIN_XZ || z > CHUNK_MAX_XZ) ||
                (y < getWorldMinHeight(chunk.world) || y > chunk.world.maxHeight - 1)
            ) return null
            return chunk.getBlock(x, y, z)
        }

        fun getWorldMinHeight(world: World): Int = if (HAS_MIN_HEIGHT_METHOD) world.minHeight else 0

        fun hasCustomBlockData(block: Block, plugin: Plugin): Boolean =
            block.chunk.persistentDataContainer.has(getKey(plugin, block), PersistentDataType.TAG_CONTAINER)

        fun isProtected(block: Block, plugin: Plugin): Boolean =
            CustomBlockData(block, plugin).isProtected()

        fun registerListener(plugin: Plugin) {
            Bukkit.getPluginManager().registerEvents(BlockDataListener(plugin), plugin)
        }

        fun getBlocksWithCustomData(plugin: Plugin, chunk: Chunk): Set<Block> {
            val dummy = NamespacedKey(plugin, "dummy")
            return getBlocksWithCustomData(chunk, dummy)
        }

        private fun getBlocksWithCustomData(chunk: Chunk, namespace: NamespacedKey): Set<Block> {
            val chunkPDC = chunk.persistentDataContainer
            return chunkPDC.keys
                .filter { it.namespace == namespace.namespace }
                .mapNotNull { getBlockFromKey(it, chunk) }
                .toSet()
        }

        fun getBlocksWithCustomData(namespace: String, chunk: Chunk): Set<Block> {
            @Suppress("DEPRECATION")
            val dummy = NamespacedKey(namespace, "dummy")
            return getBlocksWithCustomData(chunk, dummy)
        }

        fun getDataType(pdc: PersistentDataContainer, key: NamespacedKey): PersistentDataType<*, *>? {
            for (t in PRIMITIVE_DATA_TYPES) if (pdc.has(key, t)) return t
            return null
        }
    }

    @Retention(AnnotationRetention.BINARY)
    @Target(AnnotationTarget.FUNCTION)
    private annotation class PaperOnly

    private object DataType {
        val BOOLEAN: PersistentDataType<Byte, Boolean> = object : PersistentDataType<Byte, Boolean> {
            override fun getPrimitiveType(): Class<Byte> = Byte::class.java
            override fun getComplexType(): Class<Boolean> = Boolean::class.java
            override fun toPrimitive(complex: Boolean, context: PersistentDataAdapterContext): Byte =
                if (complex) 1 else 0
            override fun fromPrimitive(primitive: Byte, context: PersistentDataAdapterContext): Boolean =
                primitive == 1.toByte()
        }
    }
}
