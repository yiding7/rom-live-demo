#include <SPI.h>
#include <TFT_eSPI.h>
#include "Eye.h"

TFT_eSPI lcd;
xeo::Eye eye;
xeo::Painter painter;
uint32_t nextFrame, interval, frames, fps;
static_assert(TFT_WIDTH==160 && TFT_HEIGHT==160,"Use the Waveshare GC9D01 library");

void setup() {
    pinMode(9,INPUT_PULLUP); // BOOT, active low after reset
    Serial.begin(115200);
    lcd.init();
    lcd.setRotation(0);
    lcd.setSwapBytes(true);
    painter.init(esp_random());
    nextFrame=interval=millis();
}

void loop() {
    uint32_t now=millis();
    eye.tick(now);
    eye.button(digitalRead(9)==LOW,now);
    for (int i=0;i<128 && Serial.available();i++) {
        auto answer=eye.feed(Serial.read(),now);
        if (answer==xeo::Eye::Hello) Serial.printf("XEO-EYE 1 %s LIVE CUBE\n",xeo::version);
        if (answer==xeo::Eye::Pong)
            Serial.printf("PONG %u %u %u %d %u\n",fps,eye.events,unsigned(eye.mode),eye.look,now);
    }
    if (int32_t(now-nextFrame)<0) {delay(1);return;}
    nextFrame=now+33;
    painter.draw(eye,now);
    lcd.pushImage(0,0,160,160,painter.pixels);
    frames++;
    if (now-interval>=1000) {
        fps=(frames*1000+(now-interval)/2)/(now-interval);
        interval=now;
        frames=0;
    }
    delay(1);
}
