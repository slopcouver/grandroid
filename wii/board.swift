// Reads a Wii Balance Board that macOS already has connected and prints one JSON line per reading.
// Pairing is done elsewhere (WiiMacMote). The device is opened shared, so both can run together.
import Foundation
import IOKit.hid

setbuf(stdout, nil)
func say(_ o: [String: Any]) {
    if let d = try? JSONSerialization.data(withJSONObject: o), let s = String(data: d, encoding: .utf8) { print(s) }
}

final class Board {
    let dev: IOHIDDevice
    var cal: [[Double]] = [[], [], []]   // 0, 17 and 34 kg; order TR, BR, TL, BL
    var calBytes = [UInt8](repeating: 0, count: 24)
    var got = Set<Int>()
    var lastPrint = 0.0, lastReport = 0.0
    init(_ d: IOHIDDevice) { dev = d }

    func send(_ b: [UInt8]) {
        let r = IOHIDDeviceSetReport(dev, kIOHIDReportTypeOutput, CFIndex(b[0]), b, b.count)
        if r != kIOReturnSuccess { say(["event": "send_failed", "report": Int(b[0]), "code": String(format: "%08x", r)]) }
    }
    func write(_ addr: Int, _ v: UInt8) {
        send([0x16, 0x04, UInt8(addr >> 16 & 255), UInt8(addr >> 8 & 255), UInt8(addr & 255), 1, v] + [UInt8](repeating: 0, count: 15))
    }
    func setup() {
        let steps: [() -> Void] = [
            { self.send([0x11, 0x10]) },                                          // light on
            { self.write(0xA400F0, 0x55) }, { self.write(0xA400FB, 0x00) },       // wake the sensors
            { self.send([0x17, 0x04, 0xA4, 0x00, 0x24, 0x00, 0x18]) },            // calibration
            { self.send([0x12, 0x04, 0x34]) },                                    // steady reports
        ]
        for (i, s) in steps.enumerated() { DispatchQueue.main.asyncAfter(deadline: .now() + 0.15 * Double(i), execute: s) }
    }
    func handle(_ id: Int, _ raw: [UInt8]) {
        let b = raw.first == UInt8(truncatingIfNeeded: id) ? Array(raw.dropFirst()) : raw
        let now = Date().timeIntervalSince1970
        if id == 0x21, b.count >= 21, b[2] & 0x0F == 0 {
            let addr = Int(b[3]) << 8 | Int(b[4]), n = Int(b[2] >> 4) + 1
            for i in 0..<n { let o = addr + i - 0x24; if (0..<24).contains(o) { calBytes[o] = b[5 + i]; got.insert(o) } }
            if got.count == 24, cal[0].isEmpty {
                for r in 0..<3 { cal[r] = (0..<4).map { Double(Int(calBytes[r * 8 + $0 * 2]) << 8 | Int(calBytes[r * 8 + $0 * 2 + 1])) } }
                say(["event": "calibrated"])
            }
            return
        }
        if id == 0x20 { send([0x12, 0x04, 0x34]); return }                        // status resets the mode
        guard id == 0x32 || id == 0x34, b.count >= 10 else { return }
        lastReport = now
        guard !cal[0].isEmpty, now - lastPrint > 0.015 else { return }
        lastPrint = now
        let kg = (0..<4).map { i -> Double in
            let v = Double(Int(b[2 + i * 2]) << 8 | Int(b[3 + i * 2])), a = cal[0][i], m = cal[1][i], z = cal[2][i]
            if v < m { return m > a ? 17 * (v - a) / (m - a) : 0 }
            return z > m ? 17 + 17 * (v - m) / (z - m) : 17
        }
        say(["tr": kg[0], "br": kg[1], "tl": kg[2], "bl": kg[3], "button": b[1] & 0x08 != 0])
    }
}

var boards: [IOHIDDevice: Board] = [:]
let mgr = IOHIDManagerCreate(kCFAllocatorDefault, IOOptionBits(kIOHIDOptionsTypeNone))
let match = [0x0306, 0x0330].map { [kIOHIDVendorIDKey: 0x057E, kIOHIDProductIDKey: $0] as CFDictionary }
IOHIDManagerSetDeviceMatchingMultiple(mgr, match as CFArray)
IOHIDManagerRegisterDeviceMatchingCallback(mgr, { _, _, _, d in
    let name = IOHIDDeviceGetProperty(d, kIOHIDProductKey as CFString) as? String ?? ""
    say(["event": "device", "name": name])
    guard name.contains("WBC") else { return }
    let b = Board(d); boards[d] = b; b.setup()
}, nil)
IOHIDManagerRegisterDeviceRemovalCallback(mgr, { _, _, _, d in
    if boards.removeValue(forKey: d) != nil { say(["event": "gone"]) }
}, nil)
IOHIDManagerRegisterInputReportCallback(mgr, { _, _, sender, _, id, p, n in
    guard let sender else { return }
    let d = Unmanaged<IOHIDDevice>.fromOpaque(sender).takeUnretainedValue()
    boards[d]?.handle(Int(id), Array(UnsafeBufferPointer(start: p, count: n)))
}, nil)
IOHIDManagerScheduleWithRunLoop(mgr, CFRunLoopGetMain(), CFRunLoopMode.defaultMode.rawValue)
let r = IOHIDManagerOpen(mgr, IOOptionBits(kIOHIDOptionsTypeNone))
say(["event": r == kIOReturnSuccess ? "listening" : "open_failed", "code": String(format: "%08x", r)])
// If readings stop (another app changed the mode), ask again.
Timer.scheduledTimer(withTimeInterval: 2, repeats: true) { _ in
    for b in boards.values where Date().timeIntervalSince1970 - b.lastReport > 2 { b.setup() }
}
RunLoop.main.run()
