import AppKit
import Foundation

enum StatusBarFileDropValidator {
    static func extractRegularFileURLs(
        from urls: [URL],
        fileManager: FileManager = .default
    ) -> [URL] {
        var seen: Set<String> = []
        var result: [URL] = []

        for url in urls where url.isFileURL {
            let standardized = url.standardizedFileURL
            let path = standardized.path
            guard !path.isEmpty, !seen.contains(path) else {
                continue
            }

            var isDirectory: ObjCBool = false
            guard fileManager.fileExists(atPath: path, isDirectory: &isDirectory),
                  !isDirectory.boolValue
            else {
                continue
            }

            seen.insert(path)
            result.append(standardized)
        }

        return result
    }

    static func extractRegularFileURLs(
        from pasteboard: NSPasteboard,
        fileManager: FileManager = .default
    ) -> [URL] {
        let options: [NSPasteboard.ReadingOptionKey: Any] = [
            .urlReadingFileURLsOnly: true,
        ]
        let urls = (pasteboard.readObjects(forClasses: [NSURL.self], options: options) as? [URL]) ?? []
        return extractRegularFileURLs(from: urls, fileManager: fileManager)
    }
}

/// Transparent overlay on the NSStatusBarButton that accepts file drag-and-drop
/// while preserving standard primary and secondary click gestures.
@MainActor
final class StatusBarDropTargetView: NSView {
    private let onPrimaryClick: () -> Void
    private let onSecondaryClick: () -> Void
    private let onFilesDropped: ([URL]) -> Void
    private let onDragHoverChanged: (Bool) -> Void

    init(
        frame: NSRect,
        onPrimaryClick: @escaping () -> Void,
        onSecondaryClick: @escaping () -> Void,
        onFilesDropped: @escaping ([URL]) -> Void,
        onDragHoverChanged: @escaping (Bool) -> Void
    ) {
        self.onPrimaryClick = onPrimaryClick
        self.onSecondaryClick = onSecondaryClick
        self.onFilesDropped = onFilesDropped
        self.onDragHoverChanged = onDragHoverChanged
        super.init(frame: frame)
        registerForDraggedTypes([.fileURL])
    }

    @available(*, unavailable)
    required init?(coder: NSCoder) {
        fatalError("init(coder:) has not been implemented")
    }

    override func mouseDown(with event: NSEvent) {
        if event.modifierFlags.contains(.control) {
            onSecondaryClick()
        } else {
            onPrimaryClick()
        }
    }

    override func rightMouseDown(with event: NSEvent) {
        onSecondaryClick()
    }

    override func draggingEntered(_ sender: NSDraggingInfo) -> NSDragOperation {
        let urls = StatusBarFileDropValidator.extractRegularFileURLs(from: sender.draggingPasteboard)
        guard !urls.isEmpty else {
            return []
        }
        onDragHoverChanged(true)
        return .copy
    }

    override func draggingUpdated(_ sender: NSDraggingInfo) -> NSDragOperation {
        let urls = StatusBarFileDropValidator.extractRegularFileURLs(from: sender.draggingPasteboard)
        return urls.isEmpty ? [] : .copy
    }

    override func draggingExited(_ sender: NSDraggingInfo?) {
        onDragHoverChanged(false)
    }

    override func draggingEnded(_ sender: NSDraggingInfo) {
        onDragHoverChanged(false)
    }

    override func performDragOperation(_ sender: NSDraggingInfo) -> Bool {
        onDragHoverChanged(false)
        let urls = StatusBarFileDropValidator.extractRegularFileURLs(from: sender.draggingPasteboard)
        guard !urls.isEmpty else {
            return false
        }
        onFilesDropped(urls)
        return true
    }
}
