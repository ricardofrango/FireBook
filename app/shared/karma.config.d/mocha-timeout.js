// Decoding and encoding photos in a browser takes more than mocha's default 2 seconds
config.client = config.client || {};
config.client.mocha = config.client.mocha || {};
config.client.mocha.timeout = 60000;
