import 'package:flutter/services.dart';

class Mesh {
  static const MethodChannel _channel = MethodChannel('mesh_channel');
  static const EventChannel _events = EventChannel('mesh_events');

  static Future<void> init() async {
    await _channel.invokeMethod('init');
  }

  static Future<void> send(String msg) async {
    await _channel.invokeMethod('send', {'msg': msg});
  }

  static Stream<String> get messages {
    return _events.receiveBroadcastStream().map((event) => event.toString());
  }
}
