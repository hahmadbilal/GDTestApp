using NUnit.Framework;
using GameDistrict.Promo.Events;
using GameDistrict.Promo.Net;

namespace GameDistrict.Promo.Tests
{
    public class ErrorReasonTests
    {
        [Test]
        public void SuccessIsNotAnError()
        {
            Assert.IsNull(ErrorReasons.ForFetch(new HttpResult { Ok = true, Status = 200, Body = "{}" }));
        }

        [Test]
        public void MissingRequestIsReported()
        {
            Assert.AreEqual(ErrorReasons.NoRequest, ErrorReasons.ForFetch(null));
        }

        [TestCase(500, "http_500")]
        [TestCase(503, "http_503")]
        [TestCase(404, "http_404")]
        [TestCase(302, "http_302")]
        public void HttpStatusIsInTheReason(long status, string expected)
        {
            Assert.AreEqual(expected, ErrorReasons.ForFetch(new HttpResult { Status = status, Error = "HTTP/1.1 " + status }));
        }

        [TestCase("Request timeout")]
        [TestCase("Connection timed out")]
        public void TimeoutWithoutStatusIsTimeout(string error)
        {
            Assert.AreEqual(ErrorReasons.Timeout, ErrorReasons.ForFetch(new HttpResult { Status = 0, Error = error }));
        }

        [TestCase("Cannot connect to destination host")]
        [TestCase("Cannot resolve destination host")]
        [TestCase(null)]
        public void OtherFailuresWithoutStatusAreOffline(string error)
        {
            Assert.AreEqual(ErrorReasons.Offline, ErrorReasons.ForFetch(new HttpResult { Status = 0, Error = error }));
        }

        [Test]
        public void UnreadableOkAnswerIsBadAnswer()
        {
            Assert.AreEqual(ErrorReasons.BadAnswer, ErrorReasons.ForFetch(new HttpResult { Status = 200, Error = "response too large" }));
        }
    }
}
