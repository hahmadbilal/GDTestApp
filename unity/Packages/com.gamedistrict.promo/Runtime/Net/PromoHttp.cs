using System;
using System.Collections;
using System.Text;
using UnityEngine.Networking;

namespace GameDistrict.Promo.Net
{
    internal sealed class HttpResult
    {
        public bool Ok;
        public long Status;
        public string Body;
        public string Error;

        // A 4xx other than timeout/throttling will fail the same way on every retry.
        public bool IsPermanentFailure => Status >= 400 && Status < 500 && Status != 408 && Status != 429;
    }

    internal static class PromoHttp
    {
        public const int MaxBodyBytes = 256 * 1024;

        public static IEnumerator PostJson(string url, string json, int timeoutSeconds, Action<HttpResult> done)
        {
            UnityWebRequest request;
            try
            {
                request = new UnityWebRequest(url, UnityWebRequest.kHttpVerbPOST)
                {
                    uploadHandler = new UploadHandlerRaw(Encoding.UTF8.GetBytes(json)),
                    downloadHandler = new DownloadHandlerBuffer(),
                    timeout = timeoutSeconds
                };
                request.SetRequestHeader("Content-Type", "application/json");
            }
            catch (Exception e)
            {
                done(new HttpResult { Error = e.Message });
                yield break;
            }

            using (request)
            {
                yield return request.SendWebRequest();
                done(ToResult(request));
            }
        }

        private static HttpResult ToResult(UnityWebRequest request)
        {
            var result = new HttpResult { Status = request.responseCode };
            try
            {
                if (request.result != UnityWebRequest.Result.Success)
                {
                    result.Error = request.error ?? request.result.ToString();
                    return result;
                }

                var data = request.downloadHandler.data;
                if (data != null && data.Length > MaxBodyBytes)
                {
                    result.Error = "response too large (" + data.Length + " bytes)";
                    return result;
                }

                result.Body = data == null ? string.Empty : Encoding.UTF8.GetString(data);
                result.Ok = true;
            }
            catch (Exception e)
            {
                result.Error = e.Message;
            }
            return result;
        }
    }
}
