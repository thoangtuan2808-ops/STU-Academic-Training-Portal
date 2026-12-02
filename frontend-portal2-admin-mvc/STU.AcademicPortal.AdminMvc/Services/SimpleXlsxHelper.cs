using System.IO.Compression;
using System.Text;
using System.Xml.Linq;

namespace STU.AcademicPortal.AdminMvc.Services;

/// <summary>
/// Trình đọc/ghi tệp Excel chuẩn OOXML (.xlsx) thuần .NET 9 (không cần thư viện ngoài).
/// Đáp ứng VAL-11 / NFR-02: kiểm tra chữ ký PK + [Content_Types].xml, hỗ trợ đầy đủ UTF-8 tiếng Việt.
/// </summary>
public static class SimpleXlsxHelper
{
    public const string ContentType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    private static readonly XNamespace MainNs = "http://schemas.openxmlformats.org/spreadsheetml/2006/main";

    public static (bool Valid, string Error) ValidateOoxml(byte[] bytes)
    {
        if (bytes.Length < 4 || bytes[0] != 0x50 || bytes[1] != 0x4B)
            return (false, "Định dạng tệp không hợp lệ hoặc bị giả mạo đuôi .xlsx (sai chữ ký OOXML).");
        try
        {
            using var ms = new MemoryStream(bytes, writable: false);
            using var zip = new ZipArchive(ms, ZipArchiveMode.Read, leaveOpen: false);
            if (zip.GetEntry("[Content_Types].xml") == null)
                return (false, "Tệp không chứa cấu trúc [Content_Types].xml của chuẩn Excel .xlsx.");
            bool hasSheet = zip.Entries.Any(e => e.FullName.StartsWith("xl/worksheets/sheet", StringComparison.OrdinalIgnoreCase) && e.FullName.EndsWith(".xml", StringComparison.OrdinalIgnoreCase));
            if (!hasSheet)
                return (false, "Tệp Excel .xlsx không chứa trang tính (worksheet) hợp lệ.");
            return (true, string.Empty);
        }
        catch
        {
            return (false, "Không thể giải mã tệp Excel .xlsx. Vui lòng dùng đúng biểu mẫu chuẩn (.xlsx).");
        }
    }

    public static List<string[]> ReadFirstSheetRows(byte[] bytes, bool skipHeader = true)
    {
        var (valid, err) = ValidateOoxml(bytes);
        if (!valid) throw new InvalidDataException(err);

        using var ms = new MemoryStream(bytes, writable: false);
        using var zip = new ZipArchive(ms, ZipArchiveMode.Read, leaveOpen: false);

        var sharedStrings = new List<string>();
        var ssEntry = zip.GetEntry("xl/sharedStrings.xml");
        if (ssEntry != null)
        {
            using var ssStream = ssEntry.Open();
            var ssDoc = XDocument.Load(ssStream);
            foreach (var si in ssDoc.Descendants(MainNs + "si"))
            {
                var text = string.Concat(si.Descendants(MainNs + "t").Select(t => t.Value));
                sharedStrings.Add(text);
            }
        }

        var sheetEntry = zip.GetEntry("xl/worksheets/sheet1.xml")
            ?? zip.Entries.First(e => e.FullName.StartsWith("xl/worksheets/sheet", StringComparison.OrdinalIgnoreCase) && e.FullName.EndsWith(".xml", StringComparison.OrdinalIgnoreCase));

        using var sheetStream = sheetEntry.Open();
        var sheetDoc = XDocument.Load(sheetStream);
        var rows = new List<string[]>();
        bool isFirst = true;

        foreach (var rowEl in sheetDoc.Descendants(MainNs + "row"))
        {
            var dict = new SortedDictionary<int, string>();
            int autoIdx = 0;
            foreach (var c in rowEl.Elements(MainNs + "c"))
            {
                var cellRef = c.Attribute("r")?.Value;
                int colIdx = !string.IsNullOrWhiteSpace(cellRef) ? ParseColumnIndex(cellRef) : autoIdx;
                autoIdx = colIdx + 1;

                var type = c.Attribute("t")?.Value;
                string val = string.Empty;
                if (type == "s")
                {
                    if (int.TryParse(c.Element(MainNs + "v")?.Value, out int idx) && idx >= 0 && idx < sharedStrings.Count)
                        val = sharedStrings[idx];
                }
                else if (type == "inlineStr")
                {
                    val = string.Concat(c.Descendants(MainNs + "t").Select(t => t.Value));
                }
                else
                {
                    val = c.Element(MainNs + "v")?.Value ?? string.Empty;
                }
                dict[colIdx] = val.Trim();
            }

            if (dict.Count == 0 || dict.Values.All(string.IsNullOrWhiteSpace)) continue;

            if (isFirst && skipHeader)
            {
                isFirst = false;
                continue;
            }
            isFirst = false;

            int maxCol = dict.Keys.Max();
            var arr = new string[maxCol + 1];
            for (int i = 0; i <= maxCol; i++)
                arr[i] = dict.TryGetValue(i, out var v) ? v : string.Empty;
            rows.Add(arr);
        }
        return rows;
    }

    public static byte[] CreateXlsxBytes(string sheetName, IReadOnlyList<string> headers, IEnumerable<IReadOnlyList<string>> dataRows)
    {
        var safeSheet = new string(sheetName.Where(ch => !"[]:*?/\\".Contains(ch)).Take(31).ToArray());
        if (string.IsNullOrWhiteSpace(safeSheet)) safeSheet = "Sheet1";

        using var ms = new MemoryStream();
        using (var zip = new ZipArchive(ms, ZipArchiveMode.Create, leaveOpen: true))
        {
            WriteEntry(zip, "[Content_Types].xml",
                """
                <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
                  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
                  <Default Extension="xml" ContentType="application/xml"/>
                  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
                  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
                  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
                </Types>
                """);

            WriteEntry(zip, "_rels/.rels",
                """
                <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
                </Relationships>
                """);

            WriteEntry(zip, "xl/workbook.xml",
                $"""
                <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
                  <sheets>
                    <sheet name="{XmlEscape(safeSheet)}" sheetId="1" r:id="rId1"/>
                  </sheets>
                </workbook>
                """);

            WriteEntry(zip, "xl/_rels/workbook.xml.rels",
                """
                <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
                  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
                </Relationships>
                """);

            WriteEntry(zip, "xl/styles.xml",
                """
                <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
                  <fonts count="2">
                    <font><sz val="11"/><name val="Calibri"/></font>
                    <font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>
                  </fonts>
                  <fills count="3">
                    <fill><patternFill patternType="none"/></fill>
                    <fill><patternFill patternType="gray125"/></fill>
                    <fill><patternFill patternType="solid"><fgColor rgb="FF1E3A8A"/><bgColor indexed="64"/></patternFill></fill>
                  </fills>
                  <borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders>
                  <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
                  <cellXfs count="2">
                    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
                    <xf numFmtId="0" fontId="1" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1"/>
                  </cellXfs>
                </styleSheet>
                """);

            var sb = new StringBuilder();
            sb.Append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""");
            sb.Append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""");

            AppendRow(sb, 1, headers, isHeader: true);
            int rowNum = 2;
            foreach (var r in dataRows)
            {
                AppendRow(sb, rowNum++, r, isHeader: false);
            }

            sb.Append("</sheetData></worksheet>");
            WriteEntry(zip, "xl/worksheets/sheet1.xml", sb.ToString());
        }

        return ms.ToArray();
    }

    private static void AppendRow(StringBuilder sb, int rowIndex, IReadOnlyList<string> cols, bool isHeader)
    {
        sb.Append($"<row r=\"{rowIndex}\">");
        for (int c = 0; c < cols.Count; c++)
        {
            var colLetters = ColumnIndexToLetters(c);
            var styleAttr = isHeader ? " s=\"1\"" : string.Empty;
            sb.Append($"<c r=\"{colLetters}{rowIndex}\" t=\"inlineStr\"{styleAttr}><is><t xml:space=\"preserve\">{XmlEscape(cols[c] ?? string.Empty)}</t></is></c>");
        }
        sb.Append("</row>");
    }

    private static void WriteEntry(ZipArchive zip, string path, string content)
    {
        var entry = zip.CreateEntry(path, CompressionLevel.Fastest);
        using var writer = new StreamWriter(entry.Open(), new UTF8Encoding(false));
        writer.Write(content);
    }

    private static int ParseColumnIndex(string cellRef)
    {
        int col = 0;
        foreach (char ch in cellRef)
        {
            if (char.IsLetter(ch))
                col = col * 26 + (char.ToUpperInvariant(ch) - 'A' + 1);
            else break;
        }
        return Math.Max(0, col - 1);
    }

    private static string ColumnIndexToLetters(int index)
    {
        var sb = new StringBuilder();
        int n = index + 1;
        while (n > 0)
        {
            int rem = (n - 1) % 26;
            sb.Insert(0, (char)('A' + rem));
            n = (n - 1) / 26;
        }
        return sb.ToString();
    }

    private static string XmlEscape(string value)
        => value.Replace("&", "&amp;").Replace("<", "&lt;").Replace(">", "&gt;").Replace("\"", "&quot;").Replace("'", "&apos;");
}
