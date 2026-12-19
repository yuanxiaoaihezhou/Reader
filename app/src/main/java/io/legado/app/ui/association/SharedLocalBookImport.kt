package io.legado.app.ui.association

import android.net.Uri
import io.legado.app.R
import io.legado.app.constant.AppPattern
import io.legado.app.data.appDb
import io.legado.app.model.localBook.LocalBook
import io.legado.app.ui.book.import.local.ImportBook
import io.legado.app.utils.ArchiveUtils
import io.legado.app.utils.FileDoc
import io.legado.app.utils.openInputStream
import splitties.init.appCtx
import java.io.File

/** Own the complete input batch before showing a preview or opening a reader. */
internal fun collectSharedImportFiles(uris: List<Uri>, staging: File): List<File> =
    uris.distinct().flatMapIndexed { index, uri ->
        val doc = FileDoc.fromUri(uri, false)
        val directory = File(staging, index.toString()).apply { check(mkdirs()) }
        when {
            ArchiveUtils.isArchive(doc.name) -> ArchiveUtils.deCompress(doc, directory.path) {
                it.matches(AppPattern.bookFileRegex) || it.endsWith(".json", true) ||
                    it.matches(AppPattern.jsFileRegex)
            }
            doc.name.matches(AppPattern.bookFileRegex) -> {
                val copy = File(directory, File(doc.name).name)
                doc.openInputStream().getOrThrow().use { input ->
                    copy.outputStream().use(input::copyTo)
                }
                listOf(copy)
            }
            else -> emptyList()
        }
    }

internal fun previewSharedLocalBooks(files: List<File>): List<ImportBook> {
    check(files.isNotEmpty()) { appCtx.getString(R.string.unsupport_archivefile_entry) }
    val identities = hashSetOf<Pair<String, String>>()
    return files.map { file ->
        val doc = FileDoc.fromFile(file)
        val book = LocalBook.previewImportFile(doc.uri)
        val name = book.name
        var suffix = 2
        while (appDb.bookDao.has(book.name, book.author) || !identities.add(book.name to book.author)) {
            book.name = "$name (${suffix++})"
        }
        ImportBook(doc, false, book)
    }
}
