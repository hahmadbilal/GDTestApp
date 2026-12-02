using System;
using System.Collections.Generic;
using System.IO;
using UnityEngine;
using GameDistrict.Promo.Core;

namespace GameDistrict.Promo.Events
{
    internal interface IEventStorage
    {
        string Read();
        void Write(string contents);
    }

    internal sealed class FileEventStorage : IEventStorage
    {
        private readonly string _path;

        public FileEventStorage(string path)
        {
            _path = path;
        }

        public string Read()
        {
            try
            {
                return File.Exists(_path) ? File.ReadAllText(_path) : null;
            }
            catch (Exception e)
            {
                PromoLog.Warn("could not read event queue: " + e.Message);
                return null;
            }
        }

        // Write-then-rename so a crash mid-write never leaves a half-written queue behind.
        public void Write(string contents)
        {
            try
            {
                var dir = Path.GetDirectoryName(_path);
                if (!string.IsNullOrEmpty(dir)) Directory.CreateDirectory(dir);
                var tmp = _path + ".tmp";
                File.WriteAllText(tmp, contents);
                if (File.Exists(_path)) File.Delete(_path);
                File.Move(tmp, _path);
            }
            catch (Exception e)
            {
                PromoLog.Warn("could not save event queue: " + e.Message);
            }
        }
    }

    internal sealed class EventQueue
    {
        public const int MaxEvents = 500;

        private readonly IEventStorage _storage;
        private readonly List<PromoEvent> _events;

        public EventQueue(IEventStorage storage)
        {
            _storage = storage;
            _events = Load(storage);
        }

        public int Count => _events.Count;

        public PromoEvent Peek() => _events.Count > 0 ? _events[0] : null;

        public void Enqueue(PromoEvent e)
        {
            _events.Add(e);
            if (_events.Count > MaxEvents) _events.RemoveRange(0, _events.Count - MaxEvents);
            Persist();
        }

        public void Remove(string eventId)
        {
            if (_events.RemoveAll(e => e.event_id == eventId) > 0) Persist();
        }

        private void Persist()
        {
            var list = new PromoEventList { events = _events };
            _storage.Write(JsonUtility.ToJson(list));
        }

        private static List<PromoEvent> Load(IEventStorage storage)
        {
            var raw = storage.Read();
            if (string.IsNullOrEmpty(raw)) return new List<PromoEvent>();
            try
            {
                var list = JsonUtility.FromJson<PromoEventList>(raw);
                if (list?.events == null) return new List<PromoEvent>();
                list.events.RemoveAll(e => e == null || string.IsNullOrEmpty(e.event_id) || string.IsNullOrEmpty(e.type));
                return list.events;
            }
            catch (Exception e)
            {
                PromoLog.Warn("event queue file was corrupt, starting empty: " + e.Message);
                return new List<PromoEvent>();
            }
        }
    }
}
