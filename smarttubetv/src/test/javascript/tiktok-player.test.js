'use strict';

const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const test = require('node:test');
const vm = require('node:vm');

const origin = 'https://www.tiktok.com';
const id = '6718335390845095173';
const html = fs.readFileSync(path.join(__dirname, '../../main/assets/edify_tiktok_player.html'), 'utf8');
const script = html.match(/<script>([\s\S]*?)<\/script>/)[1];

function wrapper(post = id) {
    const commands = [];
    const events = [];
    const frame = {
        contentWindow: {postMessage: (message, destination) => commands.push({message, destination})},
        addEventListener(name, callback) {
            assert.equal(name, 'load');
            this.loaded = callback;
        }
    };
    const window = {addEventListener: (name, callback) => {
        assert.equal(name, 'message');
        window.receive = callback;
    }};
    vm.runInNewContext(script.replace('POST_ID', post), {
        document: {
            querySelector: () => ({content: {firstElementChild: frame}}),
            body: {appendChild: child => {
                assert.equal(child, frame);
                assert.equal(typeof window.receive, 'function');
                assert.equal(typeof frame.loaded, 'function');
            }}
        },
        window,
        EdifyTikTok: {postMessage: data => events.push(JSON.parse(data))}
    });
    function receive(type, value, options = {}) {
        window.receive({origin, source: frame.contentWindow, data: {'x-tiktok-player': true, type, value}, ...options});
    }
    return {window, frame, commands, events, receive};
}

test('receives documented readiness, time, state and failure for the current iframe', () => {
    const {frame, receive, events} = wrapper();
    assert.ok(frame.src.startsWith(origin + '/player/v1/' + id + '?'));
    frame.loaded();
    receive('onPlayerReady');
    receive('onStateChange', 1);
    receive('onCurrentTime', {currentTime: 10, duration: 15});
    receive('onStateChange', 0);
    assert.equal(new URL(frame.src).searchParams.get('autoplay'), '0');
    assert.equal(new URL(frame.src).searchParams.get('play_button'), '1');
    receive('onPlayerError', {errorCode: 3002, errorType: 'AUTOPLAY_ERROR'});
    assert.deepEqual(events.map(event => [event.post, event.type, event.value]), [
        [id, 'wrapperReady', null],
        [id, 'iframeUrl', frame.src],
        [id, 'iframeLoaded', null],
        [id, 'onPlayerReady', null],
        [id, 'onStateChange', 1],
        [id, 'onCurrentTime', {currentTime: 10, duration: 15}],
        [id, 'onStateChange', 0],
        [id, 'onPlayerError', {errorCode: 3002, errorType: 'AUTOPLAY_ERROR'}]
    ]);
});

test('ignores stale iframe sources, other origins, and malformed payloads', () => {
    const {receive, events} = wrapper();
    receive('onStateChange', 0, {source: {}});
    receive('onStateChange', 0, {origin: 'https://www.tiktok.com.example.org'});
    receive('onStateChange', '1');
    receive('onStateChange', 4);
    receive('onCurrentTime', {currentTime: Infinity, duration: 10});
    receive('onCurrentTime', {currentTime: 1, duration: 0});
    receive('onCurrentTime', {currentTime: 20, duration: 10});
    receive('onPlayerError', {});
    receive('unexpected', true);
    assert.deepEqual(events.slice(2).map(event => event.value), [
        {bucket: 'source', count: 1},
        {bucket: 'origin', count: 1},
        ...[1, 2, 4].map(count => ({bucket: 'payload', count})),
        {bucket: 'unknown', count: 1}
    ]);
    assert.ok(events.slice(2).every(event => event.type === 'bridgeCounter'));
});

test('preserves documented error types and filters unexpected provider text', () => {
    const {receive, events} = wrapper();
    const errors = [[1001, 'INVALID_VIDEO'], [2001, 'SERVER_ERROR'], [3001, 'PLAYBACK_ERROR']];
    for (const [errorCode, errorType] of errors) receive('onPlayerError', {errorCode, errorType});
    receive('onPlayerError', {errorCode: 9000, errorType: 'unexpected opaque provider text'});
    assert.deepEqual(events.slice(2).map(event => event.value), [
        ...errors.map(([errorCode, errorType]) => ({errorCode, errorType})),
        {errorCode: 9000, errorType: 'unrecognized'}
    ]);
});

test('targets only the official origin and supported transport commands', () => {
    const {window, commands} = wrapper();
    assert.equal(window.command('play', null), true);
    window.command('pause', null);
    window.command('seekTo', 5.5);
    assert.equal(window.command('seekTo', -1), false);
    assert.equal(window.command('seekTo', 86401), false);
    window.command('seekTo', '5');
    window.command('open', 'https://example.org/');
    assert.deepEqual(JSON.parse(JSON.stringify(commands)), [
        {message: {'x-tiktok-player': true, type: 'play', value: null}, destination: origin},
        {message: {'x-tiktok-player': true, type: 'pause', value: null}, destination: origin},
        {message: {'x-tiktok-player': true, type: 'seekTo', value: 5.5}, destination: origin}
    ]);
});

const minimalParameters = {
    controls: '1', play_button: '1', progress_bar: '0', volume_control: '0',
    fullscreen_button: '0', timestamp: '0', description: '0', music_info: '0',
    closed_caption: '0', native_context_menu: '0', rel: '0',
    autoplay: '0', loop: '0', force_muted: '0'
};

for (const [key, expected] of Object.entries(minimalParameters)) {
    test(`initial iframe sends ${key}=${expected} exactly once`, () => {
        const post = '18446744073709551615';
        const {frame, events} = wrapper(post);
        const url = new URL(frame.src);
        assert.equal(url.origin, origin);
        assert.equal(url.pathname, '/player/v1/' + post);
        assert.deepEqual(url.searchParams.getAll(key), [expected]);
        assert.deepEqual(events.find(event => event.type === 'iframeUrl'), {
            post, type: 'iframeUrl', value: frame.src
        });
    });
}
