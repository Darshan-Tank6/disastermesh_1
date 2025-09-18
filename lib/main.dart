import 'package:flutter/material.dart';
import 'mesh.dart';
import 'package:permission_handler/permission_handler.dart';

void main() async {
  WidgetsFlutterBinding.ensureInitialized();
  await initMesh();
  runApp(const DisasterMeshApp());
}

Future<void> initMesh() async {
  // Request permissions
  await [
    Permission.location,
    Permission.bluetoothScan,
    Permission.bluetoothConnect,
    Permission.nearbyWifiDevices, // Android 13+
  ].request();

  // Now start the mesh
  // await Mesh.init();
}

class DisasterMeshApp extends StatefulWidget {
  const DisasterMeshApp({super.key});

  @override
  State<DisasterMeshApp> createState() => _DisasterMeshAppState();
}

class _DisasterMeshAppState extends State<DisasterMeshApp> {
  final List<String> _messages = [];
  final TextEditingController _controller = TextEditingController();

  @override
  void initState() {
    super.initState();
    Mesh.init();
    Mesh.messages.listen((msg) {
      setState(() {
        _messages.add("Peer: $msg");
      });
    });
  }

  void _sendMessage() {
    final text = _controller.text.trim();
    if (text.isNotEmpty) {
      Mesh.send(text);
      setState(() {
        _messages.add("Me: $text");
      });
      _controller.clear();
    }
  }

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: 'DisasterMesh',
      home: Scaffold(
        appBar: AppBar(title: const Text("DisasterMesh Chat")),
        body: Column(
          children: [
            Expanded(
              child: ListView.builder(
                padding: const EdgeInsets.all(8),
                itemCount: _messages.length,
                itemBuilder: (context, index) {
                  return ListTile(title: Text(_messages[index]));
                },
              ),
            ),
            Padding(
              padding: const EdgeInsets.all(8.0),
              child: Row(
                children: [
                  Expanded(
                    child: TextField(
                      controller: _controller,
                      decoration: const InputDecoration(
                        border: OutlineInputBorder(),
                        hintText: 'Enter message',
                      ),
                    ),
                  ),
                  IconButton(
                    icon: const Icon(Icons.send),
                    onPressed: _sendMessage,
                  ),
                ],
              ),
            ),
          ],
        ),
      ),
    );
  }
}
