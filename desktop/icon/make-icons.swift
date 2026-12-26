// Draws the app icon in every size: two level meters, the right one a step louder.
//   swift desktop/icon/make-icons.swift desktop/src/main/resources/icons
// Everything sits on whole pixels, and small sizes get fewer, thicker steps.
import AppKit

func colour(_ hex: Int) -> CGColor {
    CGColor(srgbRed: CGFloat(hex >> 16) / 255, green: CGFloat(hex >> 8 & 255) / 255, blue: CGFloat(hex & 255) / 255, alpha: 1)
}

/// `tile` is the visible square; on a Mac it leaves a margin, as Apple's template asks.
func icon(size: Int, tile: Int) -> Data {
    let context = CGContext(
        data: nil, width: size, height: size, bitsPerComponent: 8, bytesPerRow: 0,
        space: CGColorSpace(name: CGColorSpace.sRGB)!, bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue)!
    let origin = (size - tile) / 2
    let square = CGRect(x: origin, y: origin, width: tile, height: tile)
    context.addPath(CGPath(roundedRect: square, cornerWidth: CGFloat(tile) * 0.225, cornerHeight: CGFloat(tile) * 0.225, transform: nil))
    context.setFillColor(colour(0x1C1512))
    context.fillPath()

    let (steps, left, height, gap) = tile >= 48 ? (7, 4, 0.068, 0.032) : tile >= 24 ? (5, 3, 0.11, 0.05) : (4, 2, 0.14, 0.07)
    func pixels(_ share: Double) -> Int { max(1, Int((share * Double(tile)).rounded())) }
    let h = pixels(height), g = pixels(gap), between = max(2, pixels(0.07) / 2 * 2)
    let w = pixels(tile >= 24 ? 0.28 : 0.3)
    let bottom = (size - (steps * h + (steps - 1) * g)) / 2
    for (x, lit) in [(size / 2 - between / 2 - w, left), (size / 2 + between / 2, left + 1)] {
        for step in 0..<steps {
            context.setFillColor(colour(step >= lit ? 0x42342B : step == left ? 0xFF5A1F : 0xFFB000))
            context.fill(CGRect(x: x, y: bottom + step * (h + g), width: w, height: h))
        }
    }
    return NSBitmapImageRep(cgImage: context.makeImage()!).representation(using: .png, properties: [:])!
}

let folder = URL(fileURLWithPath: CommandLine.arguments[1])

// The window, and Windows: the square fills the picture.
let sizes = [16, 24, 32, 48, 64, 128, 256]
var pictures: [Data] = []
for size in sizes {
    pictures.append(icon(size: size, tile: size))
    try! pictures.last!.write(to: folder.appendingPathComponent("icon-\(size).png"))
}
func little(_ value: Int, _ bytes: Int) -> [UInt8] { (0..<bytes).map { UInt8(value >> (8 * $0) & 255) } }
var ico = Data([0, 0, 1, 0, UInt8(sizes.count), 0])
var offset = 6 + 16 * sizes.count
for (size, picture) in zip(sizes, pictures) {
    let side = UInt8(size % 256) // 0 stands for 256.
    ico.append(contentsOf: [side, side, 0, 0, 1, 0, 32, 0])
    ico.append(contentsOf: little(picture.count, 4))
    ico.append(contentsOf: little(offset, 4))
    offset += picture.count
}
pictures.forEach { ico.append($0) }
try! ico.write(to: folder.appendingPathComponent("Acuity.ico"))

// The Mac.
let set = FileManager.default.temporaryDirectory.appendingPathComponent("Acuity-\(getpid()).iconset")
try! FileManager.default.createDirectory(at: set, withIntermediateDirectories: true)
for (name, size) in [("16x16", 16), ("16x16@2x", 32), ("32x32", 32), ("32x32@2x", 64), ("128x128", 128), ("128x128@2x", 256), ("256x256", 256), ("256x256@2x", 512), ("512x512", 512), ("512x512@2x", 1024)] {
    let tile = size == 16 ? 14 : size == 32 ? 28 : Int((Double(size) * 824 / 1024 / 2).rounded()) * 2
    try! icon(size: size, tile: tile).write(to: set.appendingPathComponent("icon_\(name).png"))
}
let make = Process()
make.executableURL = URL(fileURLWithPath: "/usr/bin/iconutil")
make.arguments = ["-c", "icns", set.path, "-o", folder.appendingPathComponent("Acuity.icns").path]
try! make.run()
make.waitUntilExit()
try! FileManager.default.removeItem(at: set)
