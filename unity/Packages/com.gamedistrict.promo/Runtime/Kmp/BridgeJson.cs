using System;
using System.Collections.Generic;
using System.Globalization;
using System.Text;

namespace GameDistrict.Promo.Kmp
{
    /// <summary>
    /// Small JSON reader and writer for bridge envelopes. JsonUtility cannot tell a missing key from a default
    /// value and rejects nulls in number fields, which protocol v1 uses. Objects become
    /// Dictionary&lt;string, object&gt;, arrays List&lt;object&gt;, integers long, other numbers double.
    /// </summary>
    internal static class BridgeJson
    {
        private const int MaxDepth = 32;

        /// <summary>The parsed value, or null when the text is not one complete JSON value.</summary>
        public static object Parse(string json)
        {
            if (string.IsNullOrEmpty(json)) return null;
            try
            {
                var reader = new Reader(json);
                var value = reader.ReadValue(0);
                reader.SkipWhitespace();
                return reader.AtEnd ? value : null;
            }
            catch (FormatException)
            {
                return null;
            }
        }

        public static void WriteString(StringBuilder sb, string value)
        {
            if (value == null)
            {
                sb.Append("null");
                return;
            }

            sb.Append('"');
            foreach (var c in value)
            {
                switch (c)
                {
                    case '"': sb.Append("\\\""); break;
                    case '\\': sb.Append("\\\\"); break;
                    case '\n': sb.Append("\\n"); break;
                    case '\r': sb.Append("\\r"); break;
                    case '\t': sb.Append("\\t"); break;
                    case '\b': sb.Append("\\b"); break;
                    case '\f': sb.Append("\\f"); break;
                    default:
                        if (c < 0x20 || c == (char)0x2028 || c == (char)0x2029) sb.Append("\\u").Append(((int)c).ToString("x4"));
                        else sb.Append(c);
                        break;
                }
            }
            sb.Append('"');
        }

        public static string GetString(Dictionary<string, object> obj, string key) =>
            obj.TryGetValue(key, out var v) ? v as string : null;

        public static bool GetBool(Dictionary<string, object> obj, string key) =>
            obj.TryGetValue(key, out var v) && v is bool b && b;

        public static bool TryGetNumber(Dictionary<string, object> obj, string key, out double number)
        {
            number = 0;
            if (!obj.TryGetValue(key, out var v)) return false;
            if (v is long l) number = l;
            else if (v is double d) number = d;
            else return false;
            return true;
        }

        private sealed class Reader
        {
            private readonly string _s;
            private int _i;

            public Reader(string s) => _s = s;

            public bool AtEnd => _i >= _s.Length;

            public void SkipWhitespace()
            {
                while (_i < _s.Length && (_s[_i] == ' ' || _s[_i] == '\t' || _s[_i] == '\n' || _s[_i] == '\r')) _i++;
            }

            public object ReadValue(int depth)
            {
                if (depth > MaxDepth) throw new FormatException("too deep");
                SkipWhitespace();
                if (AtEnd) throw new FormatException("unexpected end");
                var c = _s[_i];
                switch (c)
                {
                    case '{': return ReadObject(depth);
                    case '[': return ReadArray(depth);
                    case '"': return ReadString();
                    case 't': Expect("true"); return true;
                    case 'f': Expect("false"); return false;
                    case 'n': Expect("null"); return null;
                    default:
                        if (c == '-' || (c >= '0' && c <= '9')) return ReadNumber();
                        throw new FormatException("unexpected character");
                }
            }

            private Dictionary<string, object> ReadObject(int depth)
            {
                var result = new Dictionary<string, object>();
                _i++;
                SkipWhitespace();
                if (Peek() == '}')
                {
                    _i++;
                    return result;
                }

                while (true)
                {
                    SkipWhitespace();
                    if (Peek() != '"') throw new FormatException("expected key");
                    var key = ReadString();
                    SkipWhitespace();
                    if (Peek() != ':') throw new FormatException("expected colon");
                    _i++;
                    result[key] = ReadValue(depth + 1);
                    SkipWhitespace();
                    var next = Peek();
                    _i++;
                    if (next == '}') return result;
                    if (next != ',') throw new FormatException("expected comma");
                }
            }

            private List<object> ReadArray(int depth)
            {
                var result = new List<object>();
                _i++;
                SkipWhitespace();
                if (Peek() == ']')
                {
                    _i++;
                    return result;
                }

                while (true)
                {
                    result.Add(ReadValue(depth + 1));
                    SkipWhitespace();
                    var next = Peek();
                    _i++;
                    if (next == ']') return result;
                    if (next != ',') throw new FormatException("expected comma");
                }
            }

            private string ReadString()
            {
                _i++;
                var sb = new StringBuilder();
                while (true)
                {
                    if (AtEnd) throw new FormatException("unterminated string");
                    var c = _s[_i++];
                    if (c == '"') return sb.ToString();
                    if (c != '\\')
                    {
                        sb.Append(c);
                        continue;
                    }

                    if (AtEnd) throw new FormatException("bad escape");
                    var e = _s[_i++];
                    switch (e)
                    {
                        case '"': sb.Append('"'); break;
                        case '\\': sb.Append('\\'); break;
                        case '/': sb.Append('/'); break;
                        case 'b': sb.Append('\b'); break;
                        case 'f': sb.Append('\f'); break;
                        case 'n': sb.Append('\n'); break;
                        case 'r': sb.Append('\r'); break;
                        case 't': sb.Append('\t'); break;
                        case 'u':
                            if (_i + 4 > _s.Length ||
                                !int.TryParse(_s.Substring(_i, 4), NumberStyles.HexNumber, CultureInfo.InvariantCulture, out var code))
                            {
                                throw new FormatException("bad unicode escape");
                            }
                            sb.Append((char)code);
                            _i += 4;
                            break;
                        default: throw new FormatException("bad escape");
                    }
                }
            }

            private object ReadNumber()
            {
                var start = _i;
                if (Peek() == '-') _i++;
                var isInteger = true;
                while (!AtEnd)
                {
                    var c = _s[_i];
                    if (c >= '0' && c <= '9')
                    {
                        _i++;
                    }
                    else if (c == '.' || c == 'e' || c == 'E' || c == '+' || c == '-')
                    {
                        isInteger = false;
                        _i++;
                    }
                    else
                    {
                        break;
                    }
                }

                var text = _s.Substring(start, _i - start);
                if (isInteger && long.TryParse(text, NumberStyles.AllowLeadingSign, CultureInfo.InvariantCulture, out var l)) return l;
                if (double.TryParse(text, NumberStyles.Float, CultureInfo.InvariantCulture, out var d)) return d;
                throw new FormatException("bad number");
            }

            private void Expect(string word)
            {
                if (string.CompareOrdinal(_s, _i, word, 0, word.Length) != 0) throw new FormatException("bad literal");
                _i += word.Length;
            }

            private char Peek()
            {
                if (AtEnd) throw new FormatException("unexpected end");
                return _s[_i];
            }
        }
    }
}
