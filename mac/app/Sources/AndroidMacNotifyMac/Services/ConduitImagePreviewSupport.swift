import AppKit
import Foundation
import ImageIO

enum ConduitImagePreviewSupport {
    private static let supportedExtensions: Set<String> = [
        "png", "jpg", "jpeg", "webp", "heic", "heif", "gif", "tiff", "tif", "bmp"
    ]

    static func isSupportedImagePath(_ path: String) -> Bool {
        let ext = URL(fileURLWithPath: path).pathExtension.lowercased()
        return supportedExtensions.contains(ext)
    }

    static func loadPreviewImage(atPath path: String) -> NSImage? {
        guard isSupportedImagePath(path),
              FileManager.default.fileExists(atPath: path) else {
            return nil
        }
        return NSImage(contentsOfFile: path)
    }

    static func loadThumbnailCGImage(atPath path: String, maxPixelSize: Int = 128) -> CGImage? {
        guard isSupportedImagePath(path),
              FileManager.default.fileExists(atPath: path) else {
            return nil
        }
        let url = URL(fileURLWithPath: path) as CFURL
        guard let source = CGImageSourceCreateWithURL(url, nil) else {
            return nil
        }
        let options: [CFString: Any] = [
            kCGImageSourceCreateThumbnailFromImageAlways: true,
            kCGImageSourceCreateThumbnailWithTransform: true,
            kCGImageSourceThumbnailMaxPixelSize: maxPixelSize,
            kCGImageSourceShouldCacheImmediately: true
        ]
        return CGImageSourceCreateThumbnailAtIndex(source, 0, options as CFDictionary)
    }

    static func loadThumbnailImage(atPath path: String, maxPixelSize: Int = 128) -> NSImage? {
        if let cgImage = loadThumbnailCGImage(atPath: path, maxPixelSize: maxPixelSize) {
            return NSImage(cgImage: cgImage, size: NSSize(width: cgImage.width, height: cgImage.height))
        }
        return loadPreviewImage(atPath: path)
    }

    @discardableResult
    static func copyImageToPasteboard(
        atPath path: String,
        pasteboard: NSPasteboard = .general
    ) -> Bool {
        guard let image = loadPreviewImage(atPath: path) else {
            return false
        }
        pasteboard.clearContents()
        return pasteboard.writeObjects([image])
    }
}
