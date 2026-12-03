using NUnit.Framework;
using GameDistrict.Promo.Events;

namespace GameDistrict.Promo.Tests
{
    public class EventQueueTests
    {
        private sealed class MemoryStorage : IEventStorage
        {
            public string Contents;

            public string Read() => Contents;

            public void Write(string contents) => Contents = contents;
        }

        private static PromoEvent Make(string id) => new PromoEvent
        {
            app_key = "test-key",
            player = "p",
            type = EventTypes.Seen,
            target_id = 412,
            experiment_id = "exp",
            variant = "control",
            event_id = id,
            ts = 1_700_000_000
        };

        [Test]
        public void EventsSurviveARestart()
        {
            var storage = new MemoryStorage();
            var queue = new EventQueue(storage);
            queue.Enqueue(Make("a"));
            queue.Enqueue(Make("b"));

            var reloaded = new EventQueue(storage);
            Assert.AreEqual(2, reloaded.Count);
            Assert.AreEqual("a", reloaded.Peek().event_id);
            Assert.AreEqual(412, reloaded.Peek().target_id);
        }

        [Test]
        public void RemoveIsPersisted()
        {
            var storage = new MemoryStorage();
            var queue = new EventQueue(storage);
            queue.Enqueue(Make("a"));
            queue.Enqueue(Make("b"));
            queue.Remove("a");

            var reloaded = new EventQueue(storage);
            Assert.AreEqual(1, reloaded.Count);
            Assert.AreEqual("b", reloaded.Peek().event_id);
        }

        [Test]
        public void OldestEventsAreDroppedPastTheCap()
        {
            var queue = new EventQueue(new MemoryStorage());
            for (var i = 0; i < EventQueue.MaxEvents + 10; i++) queue.Enqueue(Make("e" + i));
            Assert.AreEqual(EventQueue.MaxEvents, queue.Count);
            Assert.AreEqual("e10", queue.Peek().event_id);
        }

        [TestCase("garbage{")]
        [TestCase("{\"events\": [{\"type\": \"seen\"}]}")]
        public void CorruptOrIncompleteFileStartsClean(string contents)
        {
            var queue = new EventQueue(new MemoryStorage { Contents = contents });
            Assert.AreEqual(0, queue.Count);
        }
    }
}
