package com.ricardofrango.firebook.photos

/** Not compressing photos on this platform yet: a photo over the upload limit is refused, as before. */
actual fun createImageCompressor(): ImageCompressor = NoImageCompression
