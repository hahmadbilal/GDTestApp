using System;
using System.Collections.Generic;
using System.IO;
using System.Net;
using System.Net.Sockets;
using System.Text;
using System.Text.RegularExpressions;
using System.Threading;

namespace GameDistrict.Promo.PlayModeTests
{
    // A tiny HTTP/1.1 server on a raw socket: HttpListener is not part of .NET Standard 2.1.
    internal sealed class TestPromoServer : IDisposable
    {
        public const string DefaultPromo = @"{
  ""show"": true, ""refresh_seconds"": 300, ""retry_seconds"": 10,
  ""config"": { ""enabled"": true, ""icon_after_level"": 3, ""close_delay_seconds"": 0, ""max_fullscreen_per_session"": 5,
    ""experiment"": { ""id"": ""icon_test"", ""variants"": [ { ""name"": ""control"", ""weight"": 1, ""icon_position"": ""top_right"" } ] } },
  ""items"": [ { ""id"": 412, ""name"": ""Bubble Pop"", ""store_id"": ""com.example.game2"",
    ""store_url"": ""https://play.google.com/store/apps/details?id=com.example.game2"", ""app_store_id"": 1000000412,
    ""icon_url"": ""{base}/static/icon.png"",
    ""creatives"": [ { ""url"": ""{base}/static/promo.png"", ""kind"": ""still"" } ] } ]
}";

        private static readonly byte[] Png = Convert.FromBase64String(
            "iVBORw0KGgoAAAANSUhEUgAAACAAAAAgCAIAAAD8GO2jAAAAKklEQVR42u3NQQkAAAgEsItmRKMawRQ+hMH+S/WcikAgEAgEAoFAIPgSLMihAGotMpKUAAAAAElFTkSuQmCC");

        private static readonly Regex EventIdPattern = new Regex("\"event_id\"\\s*:\\s*\"([^\"]+)\"");

        private readonly TcpListener _listener;
        private readonly Thread _acceptThread;
        private readonly object _gate = new object();
        private readonly List<string> _promoBodies = new List<string>();
        private readonly List<string> _acceptedEvents = new List<string>();
        private readonly List<string> _attemptedEventIds = new List<string>();
        private readonly HashSet<string> _storedEventIds = new HashSet<string>();
        private volatile bool _running = true;
        private int _staticRequests;
        private int _duplicates;

        public TestPromoServer()
        {
            _listener = new TcpListener(IPAddress.Loopback, 0);
            _listener.Start();
            BaseUrl = "http://127.0.0.1:" + ((IPEndPoint)_listener.LocalEndpoint).Port;
            _acceptThread = new Thread(AcceptLoop) { IsBackground = true, Name = "TestPromoServer" };
            _acceptThread.Start();
        }

        public string BaseUrl { get; }

        public volatile string PromoJson = DefaultPromo;
        public volatile string PromoRawBody;
        public volatile int PromoStatus = 200;
        public volatile int PromoDelayMs;
        public volatile int PromoDelayRequests;
        public volatile int EventStatus = 200;
        public volatile bool DropEventResponse;
        public volatile bool MissingImages;

        public int PromoRequestCount { get { lock (_gate) return _promoBodies.Count; } }

        public int EventAttemptCount { get { lock (_gate) return _attemptedEventIds.Count; } }

        public int StaticRequestCount { get { lock (_gate) return _staticRequests; } }

        public int DuplicateCount { get { lock (_gate) return _duplicates; } }

        public List<string> PromoBodies { get { lock (_gate) return new List<string>(_promoBodies); } }

        public List<string> AcceptedEvents { get { lock (_gate) return new List<string>(_acceptedEvents); } }

        public List<string> AttemptedEventIds { get { lock (_gate) return new List<string>(_attemptedEventIds); } }

        public static int FreePort()
        {
            var probe = new TcpListener(IPAddress.Loopback, 0);
            probe.Start();
            var port = ((IPEndPoint)probe.LocalEndpoint).Port;
            probe.Stop();
            return port;
        }

        public void Dispose()
        {
            _running = false;
            try
            {
                _listener.Stop();
            }
            catch (SocketException)
            {
            }
            _acceptThread.Join(1000);
        }

        private void AcceptLoop()
        {
            while (_running)
            {
                TcpClient client;
                try
                {
                    client = _listener.AcceptTcpClient();
                }
                catch (Exception)
                {
                    return;
                }
                ThreadPool.QueueUserWorkItem(_ => Handle(client));
            }
        }

        private void Handle(TcpClient client)
        {
            using (client)
            {
                try
                {
                    client.ReceiveTimeout = 5000;
                    var stream = client.GetStream();
                    if (!TryReadRequest(stream, out var method, out var path, out var body)) return;
                    Route(stream, client, method, path, body);
                }
                catch (Exception)
                {
                }
            }
        }

        private void Route(NetworkStream stream, TcpClient client, string method, string path, string body)
        {
            if (method == "POST" && path == "/v1/promo")
            {
                int requestNumber;
                lock (_gate)
                {
                    _promoBodies.Add(body);
                    requestNumber = _promoBodies.Count;
                }
                var status = PromoStatus;
                var text = status != 200 ? "{\"error\":\"test\"}" : PromoRawBody ?? PromoJson.Replace("{base}", BaseUrl);
                if (PromoDelayMs > 0 && (PromoDelayRequests == 0 || requestNumber <= PromoDelayRequests)) Thread.Sleep(PromoDelayMs);
                Write(stream, status, "application/json", Encoding.UTF8.GetBytes(text));
                return;
            }

            if (method == "POST" && path == "/v1/events")
            {
                var match = EventIdPattern.Match(body);
                var id = match.Success ? match.Groups[1].Value : string.Empty;
                lock (_gate) _attemptedEventIds.Add(id);
                if (EventStatus != 200)
                {
                    Write(stream, EventStatus, "application/json", Encoding.UTF8.GetBytes("{\"error\":\"test\"}"));
                    return;
                }
                bool duplicate;
                lock (_gate)
                {
                    duplicate = !_storedEventIds.Add(id);
                    if (duplicate) _duplicates++;
                    else _acceptedEvents.Add(body);
                }
                if (DropEventResponse)
                {
                    client.Client.LingerState = new LingerOption(true, 0);
                    client.Close();
                    return;
                }
                Write(stream, 200, "application/json", Encoding.UTF8.GetBytes("{\"ok\":true}"));
                return;
            }

            if (method == "GET" && path.StartsWith("/static/", StringComparison.Ordinal))
            {
                lock (_gate) _staticRequests++;
                if (MissingImages) Write(stream, 404, "text/plain", Encoding.UTF8.GetBytes("missing"));
                else Write(stream, 200, "image/png", Png);
                return;
            }

            Write(stream, 404, "text/plain", Encoding.UTF8.GetBytes("not found"));
        }

        private static bool TryReadRequest(NetworkStream stream, out string method, out string path, out string body)
        {
            method = path = body = null;
            var buffer = new MemoryStream();
            var chunk = new byte[4096];
            var headerEnd = -1;
            while (headerEnd < 0)
            {
                var read = stream.Read(chunk, 0, chunk.Length);
                if (read <= 0) return false;
                buffer.Write(chunk, 0, read);
                headerEnd = IndexOfHeaderEnd(buffer.GetBuffer(), (int)buffer.Length);
            }

            var all = buffer.ToArray();
            var head = Encoding.ASCII.GetString(all, 0, headerEnd);
            var lines = head.Split(new[] { "\r\n" }, StringSplitOptions.None);
            var parts = lines[0].Split(' ');
            if (parts.Length < 2) return false;
            method = parts[0];
            path = parts[1].Split('?')[0];

            var length = 0;
            foreach (var line in lines)
            {
                if (line.StartsWith("Content-Length:", StringComparison.OrdinalIgnoreCase)) int.TryParse(line.Substring(15).Trim(), out length);
            }

            var bodyStart = headerEnd + 4;
            var bodyBytes = new MemoryStream();
            bodyBytes.Write(all, bodyStart, all.Length - bodyStart);
            while (bodyBytes.Length < length)
            {
                var read = stream.Read(chunk, 0, chunk.Length);
                if (read <= 0) break;
                bodyBytes.Write(chunk, 0, read);
            }
            body = Encoding.UTF8.GetString(bodyBytes.ToArray());
            return true;
        }

        private static int IndexOfHeaderEnd(byte[] data, int length)
        {
            for (var i = 0; i + 3 < length; i++)
            {
                if (data[i] == '\r' && data[i + 1] == '\n' && data[i + 2] == '\r' && data[i + 3] == '\n') return i;
            }
            return -1;
        }

        private static void Write(NetworkStream stream, int status, string contentType, byte[] body)
        {
            var header = "HTTP/1.1 " + status + " Test\r\nContent-Type: " + contentType + "\r\nContent-Length: " + body.Length +
                         "\r\nConnection: close\r\n\r\n";
            var headerBytes = Encoding.ASCII.GetBytes(header);
            stream.Write(headerBytes, 0, headerBytes.Length);
            stream.Write(body, 0, body.Length);
            stream.Flush();
        }
    }
}
