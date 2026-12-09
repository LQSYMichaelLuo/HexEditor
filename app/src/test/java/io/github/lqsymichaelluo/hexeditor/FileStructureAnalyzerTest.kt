package io.github.lqsymichaelluo.hexeditor

import io.github.lqsymichaelluo.hexeditor.structure.model.AnalysisIssue
import io.github.lqsymichaelluo.hexeditor.structure.model.FieldNode
import io.github.lqsymichaelluo.hexeditor.structure.model.StructureAnalysisException
import io.github.lqsymichaelluo.hexeditor.structure.model.StructureNode
import io.github.lqsymichaelluo.hexeditor.structure.parser.ByteArrayByteReader
import io.github.lqsymichaelluo.hexeditor.structure.parser.ByteReader
import io.github.lqsymichaelluo.hexeditor.structure.parser.FileStructureAnalyzer
import io.github.lqsymichaelluo.hexeditor.structure.parser.ParseLimits
import io.github.lqsymichaelluo.hexeditor.structure.template.TemplateParser
import io.github.lqsymichaelluo.hexeditor.structure.template.TemplateParseException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Base64
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class FileStructureAnalyzerTest {
    @Test
    fun loadsEveryBundledTemplate() {
        val files = assets.listFiles { file -> file.extension == "json" }.orEmpty()
        assertTrue(files.size >= 30)
        for (file in files) {
            try {
                TemplateParser.parse(file.readText())
            } catch (error: TemplateParseException) {
                throw AssertionError(file.name, error)
            }
        }
    }

    @Test
    fun parsesPngWithEmptyIendAndPreservesExactRanges() = runBlocking {
        val bytes = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+a8ZkAAAAASUVORK5CYII="
        )
        val result = FileStructureAnalyzer().analyze(ByteArrayByteReader(bytes), template("png"))
        assertTrue(result.warnings.toString(), result.warnings.isEmpty())
        val width = result.root.descendants().first { it.name == "Width" }
        val widthRange = result.rangesByNode.getValue(width.id)
        assertEquals(16L, widthRange.offset)
        assertEquals(4L, widthRange.size)
        val iend = result.root.descendants().filterIsInstance<FieldNode>().first { it.valuePreview == "IEND" }
        assertEquals(4L, iend.size)
        assertEquals(bytes.size.toLong(), result.root.size)
    }

    @Test
    fun readsCommentedZipAndFindsLocalDataEvenWithDescriptor() = runBlocking {
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            zip.setComment("commented archive")
            zip.putNextEntry(ZipEntry("hello.txt"))
            zip.write("hello".toByteArray())
            zip.closeEntry()
        }
        val result = FileStructureAnalyzer().analyze(ByteArrayByteReader(output.toByteArray()), template("zip"))
        assertTrue(result.warnings.toString(), result.warnings.isEmpty())
        val compressed = result.root.descendants().first { it.name == "CompressedData" }
        assertEquals(39L, compressed.offset)
        assertTrue(compressed.size > 0)
        assertEquals(1, result.root.children.first { it.name == "CentralDirectory" }.children.size)
    }

    @Test
    fun readsZip64DirectoryAndEntriesAcrossFourGiB() = runBlocking {
        val payloadSize = 0x1_0000_0100L
        val payloadPath = "images/recovery.img"
        val directoryPath = "images/"
        val localPayload = localZipHeader(payloadPath, payloadSize)
        val directoryLocalOffset = localPayload.size + payloadSize
        val localDirectory = localZipHeader(directoryPath, 0)
        val centralDirectoryOffset = directoryLocalOffset + localDirectory.size
        val centralDirectory = centralZipHeader(payloadPath, payloadSize, 0) +
            centralZipHeader(directoryPath, 0, directoryLocalOffset)
        val footer = zip64Footer(centralDirectoryOffset, centralDirectory.size, entries = 2)
        val source = SparseZip(
            0L to localPayload,
            directoryLocalOffset to localDirectory,
            centralDirectoryOffset to (centralDirectory + footer)
        )

        ByteDocument(source).use { document ->
            val editor = HexEditorState(document)
            editor.analyzeFileStructure(template("zip"))
            val result = checkNotNull(editor.fileStructureAnalysis)

            assertTrue(result.warnings.toString(), result.warnings.isEmpty())
            val directory = result.root.children.single { it.name == "CentralDirectory" }
            assertEquals(centralDirectoryOffset, directory.offset)
            assertEquals(2, directory.children.size)
            val payloadEntry = directory.children[0]
            assertEquals(payloadPath, (payloadEntry.children.single { it.name == "FileName" } as FieldNode).valuePreview)
            val payload = payloadEntry.descendants().single { it.name == "CompressedData" }
            assertEquals(localPayload.size.toLong(), payload.offset)
            assertEquals(payloadSize, payload.size)
            assertTrue(editor.selectStructureNode(payload))
            val highlighted = checkNotNull(editor.structureRangeAt(payload.offset + payload.size - 1))
            assertEquals(payloadSize, highlighted.size)

            val directoryEntry = directory.children[1]
            assertEquals(directoryPath, (directoryEntry.children.single { it.name == "FileName" } as FieldNode).valuePreview)
            val directoryLocalFile = directoryEntry.children.single { it.name == "LocalFile" }
            assertEquals(directoryLocalOffset, directoryLocalFile.offset)
            assertTrue(editor.selectStructureNode(directoryLocalFile))
            assertEquals(directoryLocalOffset, editor.pendingJumpOffset)
        }
        assertTrue("Read ${source.bytesRead} bytes for a sparse archive", source.bytesRead < 110_000L)
    }

    @Test
    fun acceptsAnEmptyZip64AndRejectsAnInvalidLocator() = runBlocking {
        val footer = zip64Footer(0, 0, entries = 0)
        val analyzer = FileStructureAnalyzer()
        val result = analyzer.analyze(ByteArrayByteReader(footer), template("zip"))
        assertTrue(result.warnings.toString(), result.warnings.isEmpty())
        assertEquals(0, result.root.children.single { it.name == "CentralDirectory" }.children.size)

        ByteBuffer.wrap(footer).order(ByteOrder.LITTLE_ENDIAN).putLong(64, Long.MAX_VALUE)
        val invalid = analyzer.analyze(ByteArrayByteReader(footer), template("zip"))
        assertEquals(AnalysisIssue.ASSERTION, invalid.warnings.single().issue)
        assertEquals("Zip64Locator", invalid.warnings.single().field)
        assertTrue(invalid.root.children.none { it.name == "CentralDirectory" })
    }

    @Test
    fun readsGifSubblocksAndElf32BigEndianProgramHeaders() = runBlocking {
        val gif = Base64.getDecoder().decode("R0lGODlhAQABAIAAAAAAAP///yH5BAEAAAAALAAAAAABAAEAAAIBRAA7")
        val gifResult = FileStructureAnalyzer().analyze(ByteArrayByteReader(gif), template("gif"))
        assertTrue(gifResult.warnings.toString(), gifResult.warnings.isEmpty())
        assertEquals(gif.size.toLong(), gifResult.root.size)
        assertTrue(gifResult.root.descendants().any { it.name == "LZWMinimumCodeSize" })

        val elf = ByteBuffer.allocate(84).order(ByteOrder.BIG_ENDIAN)
        elf.put(hex("7F454C46010201000000000000000000"))
        elf.putShort(2).putShort(8).putInt(1)
        elf.putInt(0x1000).putInt(52).putInt(0).putInt(0)
        elf.putShort(52).putShort(32).putShort(1).putShort(40).putShort(0).putShort(0)
        elf.putInt(1)
        val elfResult = FileStructureAnalyzer().analyze(ByteArrayByteReader(elf.array()), template("elf"))
        assertTrue(elfResult.warnings.toString(), elfResult.warnings.isEmpty())
        val program = elfResult.root.descendants().first { it.name == "ProgramHeaders" }
        assertEquals(52L, program.offset)
        assertEquals(32L, program.size)
        assertEquals(84L, elfResult.coveredByteCount)
    }

    @Test
    fun highlightsOutOfLineChildrenWithoutFillingGaps() = runBlocking {
        val template = TemplateParser.parse("""
            {"name":"Sparse","root":{"fields":[
                {"kind":"scalar","name":"Tag","type":"u8"},
                {"kind":"bytes","name":"Tail","offset":8,"length":2},
                {"kind":"bytes","name":"Pointer","offset":4,"length":2},
                {"kind":"bytes","name":"Overlap","offset":5,"length":2}
            ]}}
        """.trimIndent())
        val result = FileStructureAnalyzer().analyze(ByteArrayByteReader(ByteArray(10)), template)
        assertEquals(listOf(0L to 1L, 4L to 3L, 8L to 2L),
            result.highlightRanges(result.root).map { it.offset to it.size })
        assertEquals(6L, result.coveredByteCount)
    }

    @Test
    fun parsesScopedEndianBitfieldsStridedArraysAndOutOfLineOffsets() = runBlocking {
        val template = TemplateParser.parse("""
            {
              "name":"Example",
              "definitions":{"Record":{"fields":[
                {"kind":"scalar","name":"Flags","type":"u16","bits":[{"name":"Enabled","start":8}]},
                {"kind":"bytes","name":"Preview","offset":0,"length":1,"if":"Flags.Enabled"}
              ]}},
              "root":{"fields":[
                {"kind":"scalar","name":"Count","type":"u8"},
                {"kind":"array","name":"Records","ref":"Record","countExpr":"Count","strideExpr":"3","endian":"big"},
                {"kind":"scalar","name":"Tail","type":"u8"}
              ]}
            }
        """.trimIndent())
        val result = FileStructureAnalyzer().analyze(
            ByteArrayByteReader(byteArrayOf(2, 1, 0, 99, 0, 1, 99, 7)), template
        )
        assertTrue(result.warnings.toString(), result.warnings.isEmpty())
        val records = result.root.children[1]
        assertEquals(6L, records.size)
        assertEquals(4L, records.children[1].offset)
        assertEquals(0L, records.children[0].children.last().offset)
        assertEquals(1, records.children[1].children.size)
        assertEquals(7L, result.root.children.last().offset)
        assertEquals(1L, result.rangesByNode.getValue(records.children[0].children[0].children.single().id).offset)
    }

    @Test
    fun boundsUnsignedAndHugePayloadsWithoutAllocatingTheirSize() = runBlocking {
        val reader = object : ByteReader {
            override val length = 0x1_0000_0000L
            override suspend fun read(offset: Long, size: Int): ByteArray {
                assertTrue("Unexpected read of $size bytes", size <= 16)
                return ByteArray(size)
            }
        }
        val result = FileStructureAnalyzer().analyze(reader, TemplateParser.parse("""
            {"name":"Large", "root":{"fields":[
                {"kind":"bytes","name":"Body","lengthExpr":"${'$'}size - 1"},
                {"kind":"scalar","name":"Last","type":"u8"}
            ]}}
        """.trimIndent()))
        assertEquals(reader.length, result.root.size)
        assertEquals(reader.length - 1, result.root.children.last().offset)
    }

    @Test
    fun reportsArrayLimitsAndStopsAtTruncatedSequentialFields() = runBlocking {
        val template = TemplateParser.parse("""
            {"name":"Limits","root":{"fields":[
                {"kind":"array","name":"Items","type":"u16be","count":4},
                {"kind":"scalar","name":"After","type":"u8"}
            ]}}
        """.trimIndent())
        val limited = FileStructureAnalyzer(ParseLimits(maxArrayItems = 2))
            .analyze(ByteArrayByteReader(ByteArray(9)), template)
        assertEquals(AnalysisIssue.LIMIT, limited.warnings.single().issue)
        assertEquals(2, limited.root.children.single().children.size)
        val truncated = FileStructureAnalyzer().analyze(ByteArrayByteReader(ByteArray(3)), template)
        assertEquals(AnalysisIssue.BOUNDS, truncated.warnings.single().issue)
        assertEquals(1, truncated.root.children.single().children.size)
    }

    @Test
    fun validatesTemplatesAndRejectsMismatchedSignatures() {
        assertThrows(TemplateParseException::class.java) {
            TemplateParser.parse("""{"name":"Bad","root":{"fields":[{"kind":"struct","name":"X","ref":"Missing"}]}}""")
        }
        val error = assertThrows(StructureAnalysisException::class.java) {
            runBlocking { FileStructureAnalyzer().analyze(ByteArrayByteReader(ByteArray(16)), template("png")) }
        }
        assertEquals(AnalysisIssue.SIGNATURE, error.warning.issue)
    }

    @Test
    fun readsMultibyteLeb128AndDoesNotCrossAnMp4BoxBoundary() = runBlocking {
        val wasm = hex("0061736D01000000018001") + ByteArray(128)
        val wasmResult = FileStructureAnalyzer().analyze(ByteArrayByteReader(wasm), template("wasm"))
        assertTrue(wasmResult.warnings.toString(), wasmResult.warnings.isEmpty())
        val length = wasmResult.root.descendants().filterIsInstance<FieldNode>().first { it.name == "PayloadLength" }
        assertEquals(2L, length.size)
        assertEquals("128", length.valuePreview)

        val mp4 = hex("000000186D6F6F76000000106D64617411223344556677880000000866726565")
        val mp4Result = FileStructureAnalyzer().analyze(ByteArrayByteReader(mp4), template("mp4"))
        assertTrue(mp4Result.warnings.toString(), mp4Result.warnings.isEmpty())
        assertEquals(2, mp4Result.root.children.single().children.size)
        assertEquals(24L, mp4Result.root.children.single().children.last().offset)
    }

    private fun localZipHeader(path: String, size: Long): ByteArray {
        val name = path.toByteArray()
        val large = size > 0xFFFF_FFFFL
        val extra = if (large) zipBytes(20) { putShort(1).putShort(16).putLong(size).putLong(size) }
            else byteArrayOf()
        val legacySize = if (large) -1 else size.toInt()
        return zipBytes(30 + name.size + extra.size) {
            putInt(0x04034B50).putShort(45).putShort(0).putShort(0).putInt(0)
            putInt(0).putInt(legacySize).putInt(legacySize)
            putShort(name.size.toShort()).putShort(extra.size.toShort()).put(name).put(extra)
        }
    }

    private fun centralZipHeader(path: String, size: Long, offset: Long): ByteArray {
        val name = path.toByteArray()
        val largeSize = size > 0xFFFF_FFFFL
        val largeOffset = offset > 0xFFFF_FFFFL
        val sentinelSize = if (largeSize) -1 else size.toInt()
        val sentinelOffset = if (largeOffset) -1 else offset.toInt()
        val zip64Length = (if (largeSize) 16 else 0) + (if (largeOffset) 8 else 0)
        val extra = zipBytes(11 + zip64Length) {
            putShort(0xCAFE.toShort()).putShort(3).put(byteArrayOf(1, 0, 4))
            putShort(1).putShort(zip64Length.toShort())
            if (largeSize) putLong(size).putLong(size)
            if (largeOffset) putLong(offset)
        }
        return zipBytes(46 + name.size + extra.size) {
            putInt(0x02014B50).putShort(45).putShort(45).putShort(0).putShort(0).putInt(0)
            putInt(0).putInt(sentinelSize).putInt(sentinelSize)
            putShort(name.size.toShort()).putShort(extra.size.toShort()).putShort(0)
            putShort(0).putShort(0).putInt(0).putInt(sentinelOffset).put(name).put(extra)
        }
    }

    private fun zip64Footer(directoryOffset: Long, directorySize: Int, entries: Int) = zipBytes(98) {
        putInt(0x06064B50).putLong(44).putShort(45).putShort(45).putInt(0).putInt(0)
        putLong(entries.toLong()).putLong(entries.toLong()).putLong(directorySize.toLong()).putLong(directoryOffset)
        putInt(0x07064B50).putInt(0).putLong(directoryOffset + directorySize).putInt(1)
        putInt(0x06054B50).putShort(0).putShort(0).putShort(entries.toShort()).putShort(entries.toShort())
        putInt(directorySize).putInt(if (directoryOffset > 0xFFFF_FFFFL) -1 else directoryOffset.toInt()).putShort(0)
    }

    private fun zipBytes(size: Int, write: ByteBuffer.() -> Unit): ByteArray =
        ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN).apply(write).array()

    private class SparseZip(private vararg val blocks: Pair<Long, ByteArray>) : ByteSource {
        override val size = blocks.maxOf { (start, bytes) -> start + bytes.size }
        var bytesRead = 0L
            private set

        override fun read(position: Long, target: ByteArray, length: Int) {
            assertTrue(
                "Unexpected read at $position for $length bytes",
                position >= 0 && length in 0..65_557 && length <= size - position
            )
            bytesRead += length
            target.fill(0, 0, length)
            for ((start, bytes) in blocks) {
                val first = maxOf(start, position)
                val end = minOf(start + bytes.size, position + length)
                if (first < end) {
                    bytes.copyInto(target, (first - position).toInt(), (first - start).toInt(), (end - start).toInt())
                }
            }
        }

        override fun close() = Unit
    }

    private fun template(name: String) = TemplateParser.parse(File(assets, "$name.json").readText())

    private fun StructureNode.descendants(): Sequence<StructureNode> = sequence {
        yield(this@descendants)
        for (child in children) yieldAll(child.descendants())
    }

    private fun hex(value: String): ByteArray =
        value.chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    private companion object {
        val assets = sequenceOf(File("src/main/assets/templates"), File("app/src/main/assets/templates"))
            .first(File::isDirectory)
    }
}
