package com.agon.app.privacy

import com.agon.app.data.PrivacyLevel

/**
 * Builds the document-start JavaScript that reduces fingerprinting surface.
 *
 * Honest scope: this operates at the JavaScript layer inside Android WebView.
 * It standardizes or restricts what page scripts can read (canvas, WebGL,
 * hardwareConcurrency, deviceMemory, sensors, screen, timezone…), but WebView
 * still exposes some device characteristics at lower layers (network stack,
 * TLS, GPU driver quirks). Complete hardware fingerprint hiding is not
 * possible without a custom browser engine.
 */
object FingerprintShield {

    fun build(level: PrivacyLevel, dnt: Boolean, seed: Long): String {
        val sb = StringBuilder()
        sb.append(COMMON)
        if (dnt) sb.append(DNT)
        if (level != PrivacyLevel.STANDARD) {
            sb.append(STRICT.replace("__SEED__", (seed and 0x7FFFFFFF).toString()))
        }
        if (level == PrivacyLevel.MAXIMUM) sb.append(MAXIMUM)
        return sb.toString()
    }

    private const val COMMON = """(function(){
try{Object.defineProperty(Navigator.prototype,'plugins',{get:function(){return [];},configurable:true});}catch(e){}
try{Object.defineProperty(Navigator.prototype,'mimeTypes',{get:function(){return [];},configurable:true});}catch(e){}
})();
"""

    private const val DNT = """(function(){
try{Object.defineProperty(Navigator.prototype,'doNotTrack',{get:function(){return '1';},configurable:true});}catch(e){}
try{Object.defineProperty(Navigator.prototype,'globalPrivacyControl',{get:function(){return true;},configurable:true});}catch(e){}
})();
"""

    private const val STRICT = """(function(){
var s=(__SEED__>>>0)||1;
function rnd(){s|=0;s=(s+0x6D2B79F5)|0;var t=Math.imul(s^(s>>>15),1|s);t=(t+Math.imul(t^(t>>>7),61|t))^t;return((t^(t>>>14))>>>0)/4294967296;}
try{Object.defineProperty(Navigator.prototype,'hardwareConcurrency',{get:function(){return 4;},configurable:true});}catch(e){}
try{Object.defineProperty(Navigator.prototype,'deviceMemory',{get:function(){return 4;},configurable:true});}catch(e){}
try{Object.defineProperty(Navigator.prototype,'getBattery',{value:undefined,configurable:true});}catch(e){}
try{Object.defineProperty(Navigator.prototype,'vendor',{get:function(){return 'Google Inc.';},configurable:true});}catch(e){}
try{
var origGet=CanvasRenderingContext2D.prototype.getImageData;
CanvasRenderingContext2D.prototype.getImageData=function(){var d=origGet.apply(this,arguments);try{for(var i=0;i<d.data.length;i+=97){d.data[i]=(d.data[i]+(rnd()<0.5?0:1))&255;}}catch(e){}return d;};
var noise=function(cv){try{var c=cv.getContext('2d');if(!c)return;var w=Math.min(cv.width,16),h=Math.min(cv.height,16);if(w<1||h<1)return;var d=origGet.call(c,0,0,w,h);for(var i=0;i<d.data.length;i+=41){d.data[i]=(d.data[i]+1)&255;}c.putImageData(d,0,0);}catch(e){}};
var origURL=HTMLCanvasElement.prototype.toDataURL;
HTMLCanvasElement.prototype.toDataURL=function(){noise(this);return origURL.apply(this,arguments);};
var origBlob=HTMLCanvasElement.prototype.toBlob;
if(origBlob){HTMLCanvasElement.prototype.toBlob=function(){noise(this);return origBlob.apply(this,arguments);};}
}catch(e){}
try{
var spoof=function(proto){if(!proto)return;var orig=proto.getParameter;proto.getParameter=function(p){if(p===37445)return 'Google Inc. (Intel)';if(p===37446)return 'ANGLE (Intel, Mesa Intel(R) UHD Graphics, OpenGL 4.1)';return orig.apply(this,arguments);};};
if(window.WebGLRenderingContext)spoof(WebGLRenderingContext.prototype);
if(window.WebGL2RenderingContext)spoof(WebGL2RenderingContext.prototype);
}catch(e){}
try{['Accelerometer','LinearAccelerationSensor','GravitySensor','Gyroscope','Magnetometer','AbsoluteOrientationSensor','RelativeOrientationSensor','AmbientLightSensor'].forEach(function(k){if(window[k]){Object.defineProperty(window,k,{value:undefined,configurable:true});}});}catch(e){}
try{var origAdd=EventTarget.prototype.addEventListener;var blocked={devicemotion:1,deviceorientation:1,deviceorientationabsolute:1};EventTarget.prototype.addEventListener=function(t){if(blocked[String(t)])return;return origAdd.apply(this,arguments);};}catch(e){}
try{var rw=function(v){var r=Math.round(v/100)*100;return r>0?r:v;};var sw=rw(screen.width),sh=rw(screen.height);Object.defineProperty(screen,'width',{get:function(){return sw;},configurable:true});Object.defineProperty(screen,'height',{get:function(){return sh;},configurable:true});Object.defineProperty(screen,'availWidth',{get:function(){return sw;},configurable:true});Object.defineProperty(screen,'availHeight',{get:function(){return sh;},configurable:true});}catch(e){}
try{if(navigator.permissions&&navigator.permissions.query){var origQ=navigator.permissions.query.bind(navigator.permissions);navigator.permissions.query=function(d){try{if(d&&['camera','microphone','geolocation','notifications'].indexOf(d.name)>=0){return Promise.resolve({state:'denied',onchange:null});}}catch(e){}return origQ(d);};}}catch(e){}
})();
"""

    private const val MAXIMUM = """(function(){
try{HTMLCanvasElement.prototype.toDataURL=function(){throw new Error('Blocked by Ultra Privacy Shield');};
HTMLCanvasElement.prototype.toBlob=function(cb){if(cb)cb(null);};
CanvasRenderingContext2D.prototype.getImageData=function(x,y,w,h){return new ImageData(Math.max(1,w|0),Math.max(1,h|0));};}catch(e){}
try{var origCtx=HTMLCanvasElement.prototype.getContext;HTMLCanvasElement.prototype.getContext=function(t){var k=String(t).toLowerCase();if(k==='webgl'||k==='webgl2'||k==='experimental-webgl'||k==='webgpu')return null;return origCtx.apply(this,arguments);};}catch(e){}
try{['RTCPeerConnection','webkitRTCPeerConnection','RTCDataChannel','mozRTCPeerConnection'].forEach(function(k){if(window[k]){Object.defineProperty(window,k,{value:undefined,configurable:true});}});}catch(e){}
try{Object.defineProperty(screen,'width',{get:function(){return 360;},configurable:true});Object.defineProperty(screen,'height',{get:function(){return 800;},configurable:true});Object.defineProperty(screen,'availWidth',{get:function(){return 360;},configurable:true});Object.defineProperty(screen,'availHeight',{get:function(){return 800;},configurable:true});Object.defineProperty(screen,'colorDepth',{get:function(){return 24;},configurable:true});Object.defineProperty(screen,'pixelDepth',{get:function(){return 24;},configurable:true});}catch(e){}
try{Object.defineProperty(Navigator.prototype,'language',{get:function(){return 'en-US';},configurable:true});Object.defineProperty(Navigator.prototype,'languages',{get:function(){return ['en-US','en'];},configurable:true});}catch(e){}
try{Date.prototype.getTimezoneOffset=function(){return 0;};if(window.Intl&&Intl.DateTimeFormat){var O=Intl.DateTimeFormat;var W=function(l,o){o=o||{};o.timeZone='UTC';return new O(l,o);};W.prototype=O.prototype;W.supportedLocalesOf=O.supportedLocalesOf;try{Intl.DateTimeFormat=W;}catch(e){}var origR=O.prototype.resolvedOptions;O.prototype.resolvedOptions=function(){var r=origR.apply(this,arguments);try{r.timeZone='UTC';}catch(e){}return r;};}}catch(e){}
})();
"""
}
