import AppKit
let symbols=["0","1","2","3","4","5","6","7","8","9",",","新纪录"]
print("// Four-bit alpha, baseline aligned score digits, comma and record label.\n#pragma once\n#include <stdint.h>\nnamespace xeo {")
for (i, s) in symbols.enumerated(){
    let label = i == 11
    let w = label ? 68 : 26, h = label ? 26 : 42
    var mask = [UInt8](repeating:0,count:w*h)
    let font = label ? NSFont.systemFont(ofSize:20, weight:.bold) : NSFont.monospacedDigitSystemFont(ofSize:36, weight:.bold)
    let a = NSAttributedString(string:s, attributes:[.font:font,.foregroundColor:NSColor.white])
    let ctx = CGContext(data:&mask,width:w,height:h,bitsPerComponent:8,bytesPerRow:w,space:CGColorSpaceCreateDeviceGray(),bitmapInfo:0)!
    NSGraphicsContext.current = NSGraphicsContext(cgContext:ctx,flipped:false)
    a.draw(at:NSPoint(x:(CGFloat(w)-a.size().width)/2,y:(CGFloat(h)-a.size().height)/2))
    NSGraphicsContext.current = nil
    let name=label ? "recordText" : "digit\(i)"
    print("static const uint8_t \(name)[] = {")
    for y in 0..<h {
        var line="  "
        for x in stride(from:0,to:w,by:2) {line+=String(Int(mask[y*w+x]&240)+Int(mask[y*w+x+1]>>4))+","}
        print(line)
    }
    print("};")
}
print("static const uint8_t *const digits[]={digit0,digit1,digit2,digit3,digit4,digit5,digit6,digit7,digit8,digit9,digit10};\n}")
