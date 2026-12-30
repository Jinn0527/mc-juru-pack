// 주루마블 런처 — 서버 상태(인원·머리) 표시 + Prism 설치/모드팩 설치/원클릭 실행
// 빌드: C:\Windows\Microsoft.NET\Framework64\v4.0.30319\csc.exe (C# 5 문법만 사용)
using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.IO;
using System.Linq;
using System.Net;
using System.Net.Sockets;
using System.Reflection;
using System.Text;
using System.Text.RegularExpressions;
using System.Threading.Tasks;
using System.Web.Script.Serialization;
using System.Windows.Forms;

class Launcher : Form
{
    const string SERVER = "mc.jiyn.org";
    const int PORT = 25565;

    Image bg;
    string playersText = "PLAYERS  …";
    bool online = false;
    List<KeyValuePair<string, string>> players = new List<KeyValuePair<string, string>>(); // name, uuid
    Dictionary<string, Image> heads = new Dictionary<string, Image>();
    List<KeyValuePair<Rectangle, string>> headRects = new List<KeyValuePair<Rectangle, string>>();
    string status = "";
    Button play;
    LinkLabel reinstall, copy;
    ToolTip tip = new ToolTip();
    string lastTip = null;
    bool busy = false, waitPack = false;
    bool launcherUpdate = false;                 // 새 런처(exe)가 올라와 있음
    volatile bool gameRunning = false;           // 마크가 켜져 있음 (뒤에서 2초마다 확인)
    volatile bool prismRunning = false;
    DateTime launchedAt = DateTime.MinValue;     // [플레이] 누른 시각 (마크가 뜰 때까지 다시 못 누르게)
    static readonly Color GREEN = Color.FromArgb(27, 217, 106), GREEN_TXT = Color.FromArgb(10, 30, 15);
    static readonly Color GRAY = Color.FromArgb(105, 110, 118), GRAY_TXT = Color.FromArgb(205, 208, 212);
    Font fSmall = new Font("Malgun Gothic", 9f), fMid = new Font("Malgun Gothic", 10.5f), fBold = new Font("Malgun Gothic", 10.5f, FontStyle.Bold);

    [STAThread]
    static void Main()
    {
        ServicePointManager.SecurityProtocol = (SecurityProtocolType)3072; // TLS 1.2
        Application.EnableVisualStyles();
        if (SelfUpdate()) return;
        Application.Run(new Launcher());
    }

    // ---- 런처 자동 업데이트: 공개 저장소 latest 릴리스의 version.txt 가 더 크면 exe 를 바꿔치고 재실행 ----
    const int VERSION = 9; // 런처 코드 고칠 때마다 +1 (mc-juru-pack/launcher/version.txt 도 같이)
    const string REL = "https://github.com/Jinn0527/mc-juru-pack/releases/download/latest/";

    static byte[] Get(string url, int timeoutMs)
    {
        var req = (HttpWebRequest)WebRequest.Create(url);
        req.UserAgent = "juru-marble-launcher";
        req.Timeout = timeoutMs; req.ReadWriteTimeout = timeoutMs;
        req.CachePolicy = new System.Net.Cache.RequestCachePolicy(System.Net.Cache.RequestCacheLevel.NoCacheNoStore);
        using (var res = req.GetResponse())
        using (var s = res.GetResponseStream())
        using (var ms = new MemoryStream()) { s.CopyTo(ms); return ms.ToArray(); }
    }

    static bool SelfUpdate()
    {
        var exe = Application.ExecutablePath;
        var old = exe + ".old";
        try { if (File.Exists(old)) File.Delete(old); } catch { }
        try
        {
            int latest;
            if (!int.TryParse(Encoding.ASCII.GetString(Get(REL + "version.txt", 4000)).Trim(), out latest) || latest <= VERSION) return false;
            var b = Get(REL + "JuruLauncher.exe", 60000);
            if (b.Length < 100000 || b[0] != 'M' || b[1] != 'Z') return false; // 깨진 파일 방지
            File.Move(exe, old);            // 실행 중인 exe 도 이름 바꾸기는 됨
            try { File.WriteAllBytes(exe, b); }
            catch { File.Move(old, exe); return false; }
            Process.Start(exe);
            return true;
        }
        catch { return false; } // 오프라인 등 → 지금 버전 그대로 실행
    }

    Launcher()
    {
        Text = "주루마블 런처";
        ClientSize = new Size(1000, 563);
        FormBorderStyle = FormBorderStyle.FixedSingle;
        MaximizeBox = false;
        StartPosition = FormStartPosition.CenterScreen;
        DoubleBuffered = true;
        bg = Image.FromStream(Res("bg.jpg"));
        try { Icon = Icon.ExtractAssociatedIcon(Application.ExecutablePath); } catch { }

        play = new Button();
        play.Bounds = new Rectangle(790, 478, 190, 58);
        play.FlatStyle = FlatStyle.Flat;
        play.FlatAppearance.BorderSize = 0;
        play.Font = new Font("Malgun Gothic", 17f, FontStyle.Bold);
        play.Cursor = Cursors.Hand;
        play.Click += delegate { OnPlay(); };
        Controls.Add(play);

        reinstall = MakeLink("모드팩 다시 설치", 790, 452);
        reinstall.LinkClicked += delegate { if (gameRunning) SetStatus("게임을 끈 다음에 다시 눌러주세요"); else if (!busy) InstallPack(); };
        copy = MakeLink("주소 복사", 915, 452);
        copy.LinkClicked += delegate { Clipboard.SetText(SERVER); SetStatus("서버 주소 복사됨: " + SERVER); };

        MouseMove += OnMove;
        Shown += delegate { Start(); };
    }

    /// 창이 뜬 다음 시작 (그 전엔 BeginInvoke 를 못 씀)
    void Start()
    {
        RebuildNews();
        RefreshState();
        if (HasPrism() && FindPack() == 2) SetStatus("준비 완료! [플레이]를 누르면 바로 접속해요");

        var t = new Timer(); t.Interval = 15000; t.Tick += delegate { Ping(); }; t.Start();
        var s = new Timer(); s.Interval = 1500; s.Tick += delegate { if (!busy) RefreshState(); }; s.Start();
        var u = new Timer(); u.Interval = 60000; u.Tick += delegate { CheckUpdates(); }; u.Start(); // 1분마다 업데이트·공지 확인
        var n = new Timer(); n.Interval = 33; n.Tick += delegate { NewsTick(); }; n.Start();
        var th = new System.Threading.Thread(WatchGame); th.IsBackground = true; th.Start();
        Ping();
        CheckUpdates();
    }

    /// 마크가 켜져 있는지 뒤에서 계속 확인 (느릴 수 있어서 화면과 따로)
    void WatchGame()
    {
        while (true)
        {
            bool g = GameRunning(), pr = Process.GetProcessesByName("prismlauncher").Length > 0;
            bool changed = g != gameRunning;
            gameRunning = g; prismRunning = pr;
            if (changed)
                try { BeginInvoke((Action)(() => { if (gameRunning) { launchedAt = DateTime.MinValue; SetStatus("게임 하는 중! 게임을 끄면 다시 [플레이]할 수 있어요"); } else SetStatus(""); if (!busy) RefreshState(); })); } catch { }
            System.Threading.Thread.Sleep(2000);
        }
    }

    /// [플레이] 누르고 마크가 뜨기 전: 처음 15초는 무조건, 그 뒤엔 Prism 이 켜져 있는 동안 최대 2분
    bool Launching()
    {
        var sec = (DateTime.Now - launchedAt).TotalSeconds;
        return sec < 15 || (sec < 120 && prismRunning);
    }

    LinkLabel MakeLink(string text, int x, int y)
    {
        var l = new LinkLabel();
        l.Text = text; l.Location = new Point(x, y); l.AutoSize = true;
        l.Font = fSmall; l.BackColor = Color.Transparent;
        l.LinkColor = Color.FromArgb(200, 230, 255); l.ActiveLinkColor = Color.White;
        Controls.Add(l);
        return l;
    }

    static Stream Res(string name)
    {
        return Assembly.GetExecutingAssembly().GetManifestResourceStream(name);
    }

    // ===== 그리기 =====
    Bitmap back;
    protected override void OnPaintBackground(PaintEventArgs e)
    {
        if (back == null || back.Size != ClientSize) { back = new Bitmap(ClientSize.Width, ClientSize.Height); using (var bgG = Graphics.FromImage(back)) DrawBack(bgG); }
        e.Graphics.DrawImageUnscaled(back, 0, 0);
    }
    void DrawBack(Graphics g)
    {
        g.InterpolationMode = InterpolationMode.HighQualityBicubic;
        // 배경: 창을 꽉 채우게(cover)
        float sc = Math.Max(ClientSize.Width / (float)bg.Width, ClientSize.Height / (float)bg.Height);
        int w = (int)(bg.Width * sc), h = (int)(bg.Height * sc);
        g.DrawImage(bg, (ClientSize.Width - w) / 2, (ClientSize.Height - h) / 2, w, h);

        // 아래 어두운 띠: 370~450 은 점점 진하게, 450 아래는 진하게 고정
        for (int y = 370; y < 450; y++)
            using (var b = new SolidBrush(Color.FromArgb((y - 370) * 200 / 80, 8, 12, 24)))
                g.FillRectangle(b, 0, y, ClientSize.Width, 1);
        using (var b = new SolidBrush(Color.FromArgb(200, 8, 12, 24)))
            g.FillRectangle(b, 0, 450, ClientSize.Width, ClientSize.Height - 450);
    }
    protected override void OnPaint(PaintEventArgs e)
    {
        var g = e.Graphics;
        g.TextRenderingHint = System.Drawing.Text.TextRenderingHint.AntiAlias;

        // 왼쪽: 서버 / 인원 / 머리
        using (var dot = new SolidBrush(online ? Color.FromArgb(90, 230, 120) : Color.FromArgb(240, 90, 90)))
            g.FillEllipse(dot, 24, 459, 10, 10);
        g.DrawString(SERVER, fBold, Brushes.White, 40, 452);
        g.DrawString(playersText, fMid, Brushes.White, 175, 452);

        headRects.Clear();
        g.InterpolationMode = InterpolationMode.NearestNeighbor;
        g.PixelOffsetMode = PixelOffsetMode.Half;
        int x = 24;
        foreach (var p in players.Take(12))
        {
            var r = new Rectangle(x, 486, 36, 36);
            Image img;
            lock (heads) heads.TryGetValue(p.Value, out img);
            if (img != null) g.DrawImage(img, r);
            else using (var b = new SolidBrush(Color.FromArgb(120, 255, 255, 255))) g.FillRectangle(b, r);
            using (var pen = new Pen(Color.FromArgb(160, 0, 0, 0))) g.DrawRectangle(pen, r);
            headRects.Add(new KeyValuePair<Rectangle, string>(r, p.Key));
            x += 42;
        }
        if (players.Count == 0 && online)
            g.DrawString("지금은 아무도 없어요. 첫 번째로 들어가 보세요!", fSmall, Brushes.LightGray, 24, 494);

        // 가운데: NEWS (공지 여러 개면 위로 올라가며 차례로)
        using (var b = new SolidBrush(Color.FromArgb(255, 220, 120))) g.DrawString("NEWS", fBold, b, 540, 452);
        DrawNews(g);

        // 오른쪽 아래: 진행 상태
        if (!string.IsNullOrEmpty(status))
        {
            var sz = g.MeasureString(status, fSmall, 560);
            var sr = new RectangleF(ClientSize.Width - 20 - sz.Width, 418, sz.Width + 2, sz.Height);
            using (var b = new SolidBrush(Color.FromArgb(170, 0, 0, 0))) g.FillRectangle(b, sr.X - 8, sr.Y - 4, sr.Width + 16, sr.Height + 8);
            g.DrawString(status, fSmall, Brushes.White, sr);
        }
    }

    void OnMove(object s, MouseEventArgs e)
    {
        string name = null;
        foreach (var kv in headRects) if (kv.Key.Contains(e.Location)) name = kv.Value;
        if (name != lastTip) { lastTip = name; if (name == null) tip.Hide(this); else tip.Show(name, this, e.X + 12, e.Y + 12); }
    }

    void SetStatus(string s) { status = s; Invalidate(); }

    // ===== 공지 =====
    // 릴리스의 news.txt (한 줄 = 공지 하나, # 으로 시작하면 무시). 보이는 칸은 그대로, 글씨만 위로 올라감
    static readonly Rectangle NEWS = new Rectangle(540, 476, 235, 60);
    const int HOLD = 4000, SLIDE = 700;          // 멈춰 있는 시간 / 올라가는 시간 (ms)
    List<string> fileNews = new List<string>();
    string motdNews = "", newsKey = null;
    List<string> newsShown = new List<string>();
    List<float> newsTop = new List<float>();     // 공지마다 시작 높이
    List<float> newsStops = new List<float>();   // 멈추는 높이 (마지막은 한 바퀴 돈 자리)
    float newsTotal = 0, newsY = 0;
    Stopwatch newsClock = Stopwatch.StartNew();

    static List<string> ParseNews(string txt)
    {
        // Mono의 단일 char 오버로드는 Windows .NET Framework 4.8에 없다.
        return txt.TrimStart(new[] { '\uFEFF' }).Split(new[] { '\n' })
            .Select(l => l.Trim()).Where(l => l.Length > 0 && l[0] != '#').ToList();
    }

    void RebuildNews()
    {
        var l = new List<string>();
        if (checkedOnce && !online) l.Add("서버가 꺼져 있어요. 잠시 후 다시 확인해요.");
        if (online && motdNews.Length > 0) l.Add(motdNews);
        l.AddRange(fileNews);
        if (l.Count == 0) l.Add(checkedOnce ? "주루마블 시즌2에 어서 오세요! 초성퀴즈는 채팅으로 참여해 주세요." : "서버 상태 확인 중...");
        var key = string.Join("\n", l.ToArray());
        if (key == newsKey) return;              // 그대로면 올라가던 것 계속
        newsKey = key; newsShown = l;
        newsTop.Clear(); newsStops.Clear(); newsTotal = 0; newsY = 0;
        using (var g = CreateGraphics())
            foreach (var t in l)
            {
                float h = Math.Max(NEWS.Height, (float)Math.Ceiling(g.MeasureString(t, fSmall, NEWS.Width).Height) + 2);
                newsTop.Add(newsTotal); newsStops.Add(newsTotal);
                for (float y = NEWS.Height / 2; y < h - NEWS.Height; y += NEWS.Height / 2) newsStops.Add(newsTotal + y); // 긴 공지는 나눠서
                if (h > NEWS.Height) newsStops.Add(newsTotal + h - NEWS.Height);
                newsTotal += h;
            }
        newsStops.Add(newsTotal);
        newsClock = Stopwatch.StartNew();
        Invalidate();
    }

    /// 시간 → 지금 올라간 높이
    float NewsPos(long ms)
    {
        int n = newsStops.Count - 1;
        if (n < 2) return 0;                     // 공지 하나고 다 보이면 안 움직임
        long t = ms % ((long)n * (HOLD + SLIDE));
        int i = (int)(t / (HOLD + SLIDE));
        double k = Math.Max(0, t - (long)i * (HOLD + SLIDE) - HOLD) / (double)SLIDE;
        k = k * k * (3 - 2 * k);                 // 부드럽게
        return (float)(newsStops[i] + (newsStops[i + 1] - newsStops[i]) * k);
    }

    void NewsTick()
    {
        if (WindowState == FormWindowState.Minimized || newsStops.Count == 0) return;
        float y = NewsPos(newsClock.ElapsedMilliseconds);
        if (y == newsY) return;
        newsY = y; Invalidate(NEWS);
    }

    void DrawNews(Graphics g)
    {
        var st = g.Save();
        g.PixelOffsetMode = PixelOffsetMode.Default;
        g.SetClip(NEWS, CombineMode.Intersect);
        for (int i = 0; i <= newsShown.Count && newsShown.Count > 0; i++)   // 끝에 첫 공지를 한 번 더 (이어서 돌게)
        {
            float y = NEWS.Y + (i < newsShown.Count ? newsTop[i] : newsTotal) - newsY;
            if (y >= NEWS.Bottom || (i == newsShown.Count && newsStops.Count < 3)) continue;
            g.DrawString(newsShown[i % newsShown.Count], fSmall, Brushes.White, new RectangleF(NEWS.X, y, NEWS.Width, 2000));
        }
        g.Restore(st);
    }

    // ===== 업데이트 확인 (1분마다, 작은 파일만) =====
    bool checking = false;
    void CheckUpdates()
    {
        if (checking) return;
        checking = true;
        Task.Run(() =>
        {
            try
            {
                string have = latestPack == null ? null : LatestVersion(), pv = GetText("pack-version.txt");
                if (latestPack == null || (pv != null && pv != have)) FetchLatestPack();   // 바뀌었을 때만 모드팩을 통째로 받음
                int lv;
                bool lu = int.TryParse(GetText("version.txt") ?? "", out lv) && lv > VERSION;
                // 공지 처리는 UI 스레드 밖에서 끝낸다. 실패해도 기존 공지와 업데이트 버튼을 유지한다.
                List<string> news = null;
                try
                {
                    var nt = GetText("news.txt");
                    if (nt != null) news = ParseNews(nt);
                }
                catch (Exception ex) { Trace.TraceWarning("공지 읽기 실패: {0}", ex.Message); }
                BeginInvoke((Action)(() =>
                {
                    if (lu) launcherUpdate = true;
                    if (news != null) { fileNews = news; RebuildNews(); }
                    if (!busy) RefreshState();
                }));
            }
            catch { }
            finally { checking = false; }
        });
    }
    static string GetText(string name)
    {
        try { return Encoding.UTF8.GetString(Get(REL + name, 8000)).Trim(); } catch { return null; }
    }

    /// 새 런처로 바꾸고 저절로 다시 켜기
    void UpdateLauncher()
    {
        busy = true; StylePlay("업데이트 중", false);
        SetStatus("런처 업데이트 중... 잠시 후 저절로 다시 켜져요");
        Task.Run(() =>
        {
            bool ok = SelfUpdate();
            BeginInvoke((Action)(() =>
            {
                if (ok) { Close(); return; }
                busy = false; SetStatus("런처 업데이트 실패. 잠시 후 다시 눌러주세요"); RefreshState();
            }));
        });
    }

    void StylePlay(string text, bool on)
    {
        if (play.Text == text && play.BackColor == (on ? GREEN : GRAY)) return;
        play.Text = text;
        play.Font = new Font("Malgun Gothic", text.Length > 4 ? 15f : 17f, FontStyle.Bold);
        play.BackColor = on ? GREEN : GRAY;
        play.ForeColor = on ? GREEN_TXT : GRAY_TXT;
        play.FlatAppearance.MouseOverBackColor = on ? Color.FromArgb(60, 232, 130) : GRAY;
        play.FlatAppearance.MouseDownBackColor = on ? Color.FromArgb(20, 180, 88) : GRAY;
        play.Cursor = on ? Cursors.Hand : Cursors.Default;
    }

    // ===== 서버 상태 (마인크래프트 서버 목록 핑) =====
    void Ping()
    {
        Task.Run(() =>
        {
            try
            {
                var json = SlpJson();
                var ser = new JavaScriptSerializer();
                var d = ser.Deserialize<Dictionary<string, object>>(json);
                var pl = (Dictionary<string, object>)d["players"];
                var list = new List<KeyValuePair<string, string>>();
                object sample;
                if (pl.TryGetValue("sample", out sample) && sample != null)
                    foreach (Dictionary<string, object> o in (System.Collections.ArrayList)sample)
                        list.Add(new KeyValuePair<string, string>((string)o["name"], ((string)o["id"]).Replace("-", "")));
                string motd = Regex.Replace(Flatten(d.ContainsKey("description") ? d["description"] : ""), "§.", "").Trim();
                foreach (var p in list)
                    LoadHead(p.Value);
                BeginInvoke((Action)(() =>
                {
                    online = true; checkedOnce = true;
                    playersText = "PLAYERS  " + pl["online"] + " / " + pl["max"];
                    players = list;
                    motdNews = motd != "A Minecraft Server" ? motd : "";
                    RebuildNews();
                    Invalidate();
                }));
            }
            catch
            {
                BeginInvoke((Action)(() => { online = false; checkedOnce = true; playersText = "서버 꺼짐"; players.Clear(); RebuildNews(); Invalidate(); }));
            }
        });
    }

    bool checkedOnce = false;   // 서버 상태를 한 번이라도 확인했나

    // ===== 플레이어 머리: 모장 스킨에서 직접 얼굴을 잘라 씀 (mc-heads.net 은 일부 사람이 스티브로 나옴) =====
    Dictionary<string, DateTime> headRetry = new Dictionary<string, DateTime>();
    void LoadHead(string uuid)
    {
        lock (heads)
        {
            DateTime at;
            if (headRetry.TryGetValue(uuid, out at) ? DateTime.Now < at : heads.ContainsKey(uuid)) return;
            headRetry[uuid] = DateTime.Now.AddMinutes(2);      // 실패하면 2분 뒤 다시
        }
        Image img = null; bool real = false;
        try { img = MojangHead(uuid); real = img != null; } catch { }
        if (img == null)
        {
            lock (heads) { Image old; if (heads.TryGetValue(uuid, out old) && old != null) return; }
            try { img = Image.FromStream(new MemoryStream(Get("https://mc-heads.net/avatar/" + uuid + "/36", 8000))); } catch { }
        }
        lock (heads)
        {
            heads[uuid] = img;
            if (real) headRetry[uuid] = DateTime.Now.AddMinutes(30);   // 스킨 바꾼 것도 30분이면 반영
        }
    }
    static Image MojangHead(string uuid)
    {
        var ser = new JavaScriptSerializer();
        var prof = ser.Deserialize<Dictionary<string, object>>(Encoding.UTF8.GetString(Get("https://sessionserver.mojang.com/session/minecraft/profile/" + uuid, 8000)));
        foreach (Dictionary<string, object> pr in (System.Collections.ArrayList)prof["properties"])
        {
            if ((string)pr["name"] != "textures") continue;
            var tx = ser.Deserialize<Dictionary<string, object>>(Encoding.UTF8.GetString(Convert.FromBase64String((string)pr["value"])));
            object skin;
            if (!((Dictionary<string, object>)tx["textures"]).TryGetValue("SKIN", out skin)) return null;
            var url = ((string)((Dictionary<string, object>)skin)["url"]).Replace("http://", "https://");
            if (!url.StartsWith("https://textures.minecraft.net/")) return null;
            return FaceOf(Get(url, 8000));
        }
        return null;
    }
    /// 스킨 그림 → 얼굴 8×8 (겉 레이어까지 겹침)
    static Image FaceOf(byte[] png)
    {
        using (var src = new Bitmap(new MemoryStream(png)))
        {
            var face = new Bitmap(8, 8);
            for (int y = 0; y < 8; y++)
                for (int x = 0; x < 8; x++)
                {
                    var c = src.GetPixel(8 + x, 8 + y);
                    var h = src.GetPixel(40 + x, 8 + y);
                    if (src.Height < 64) h = Color.Transparent;   // 옛날 스킨은 겉 레이어가 까맣게 차 있기도 함
                    int a = h.A;
                    face.SetPixel(x, y, Color.FromArgb(255, (h.R * a + c.R * (255 - a)) / 255, (h.G * a + c.G * (255 - a)) / 255, (h.B * a + c.B * (255 - a)) / 255));
                }
            return face;
        }
    }

    static string Flatten(object desc)
    {
        if (desc is string) return (string)desc;
        var d = desc as Dictionary<string, object>;
        if (d == null) return "";
        var sb = new StringBuilder();
        object t; if (d.TryGetValue("text", out t)) sb.Append(t);
        object ex; if (d.TryGetValue("extra", out ex) && ex is System.Collections.ArrayList)
            foreach (var e in (System.Collections.ArrayList)ex) sb.Append(Flatten(e));
        return sb.ToString();
    }

    static string SlpJson()
    {
        using (var c = new TcpClient())
        {
            var ar = c.BeginConnect(SERVER, PORT, null, null);
            if (!ar.AsyncWaitHandle.WaitOne(4000)) throw new TimeoutException();
            c.EndConnect(ar);
            var s = c.GetStream(); s.ReadTimeout = 5000;
            var body = new List<byte>();
            body.AddRange(VarInt(0)); body.AddRange(VarInt(767));
            var hb = Encoding.UTF8.GetBytes(SERVER); body.AddRange(VarInt(hb.Length)); body.AddRange(hb);
            body.Add((byte)(PORT >> 8)); body.Add((byte)(PORT & 255)); body.AddRange(VarInt(1));
            var pk = new List<byte>(VarInt(body.Count)); pk.AddRange(body);
            s.Write(pk.ToArray(), 0, pk.Count);
            s.Write(new byte[] { 1, 0 }, 0, 2);
            ReadVarInt(s); ReadVarInt(s);
            int len = ReadVarInt(s);
            var buf = new byte[len]; int r = 0;
            while (r < len) { int n = s.Read(buf, r, len - r); if (n <= 0) throw new IOException(); r += n; }
            return Encoding.UTF8.GetString(buf);
        }
    }

    static byte[] VarInt(int v)
    {
        var o = new List<byte>(); uint u = (uint)v;
        do { byte b = (byte)(u & 0x7F); u >>= 7; if (u != 0) b |= 0x80; o.Add(b); } while (u != 0);
        return o.ToArray();
    }

    static int ReadVarInt(Stream s)
    {
        int n = 0, i = 0, b;
        do { b = s.ReadByte(); if (b < 0) throw new IOException(); n |= (b & 0x7F) << (7 * i++); } while ((b & 0x80) != 0);
        return n;
    }

    // ===== 설치 상태 (Prism Launcher 포터블을 런처 전용 폴더에 둔다) =====
    const string PRISM_URL = "https://github.com/PrismLauncher/PrismLauncher/releases/download/12.0.0/PrismLauncher-Windows-MinGW-w64-Portable-12.0.0.zip";
    static readonly string PRISM_DIR = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "JuruMarble", "PrismLauncher");
    static string PrismExe { get { return Path.Combine(PRISM_DIR, "prismlauncher.exe"); } }

    static bool HasPrism() { return File.Exists(PrismExe); }

    /// 우리 모드팩이 들어간 인스턴스 폴더 이름(-l 에 넘김). 여러 개면 가장 최근 것. 없으면 null
    static string FindInstance(bool needAutoconnect)
    {
        var root = Path.Combine(PRISM_DIR, "instances");
        if (!Directory.Exists(root)) return null;
        string best = null; DateTime bt = DateTime.MinValue;
        foreach (var d in Directory.GetDirectories(root))
        {
            var mods = Path.Combine(d, "minecraft", "mods");
            if (!Directory.Exists(mods)) mods = Path.Combine(d, ".minecraft", "mods");
            if (!Directory.Exists(mods)) continue;
            bool branded = Directory.GetFiles(mods, "jurumarble-ui-*.jar").Length > 0;
            if (!branded && (Path.GetFileName(d) != "주루마블" ||
                Directory.GetFiles(mods, "autoconnect-fabric-*.jar").Length == 0)) continue;
            if (needAutoconnect && Directory.GetFiles(mods, "autoconnect-fabric-*.jar").Length == 0) continue;
            var t = Directory.GetCreationTime(d);
            if (t > bt) { bt = t; best = Path.GetFileName(d); }
        }
        return best;
    }

    const string PACK_URL = "https://github.com/Jinn0527/mc-juru-pack/releases/download/latest/juru.mrpack";
    static byte[] latestPack; // 온라인에서 받은 최신 모드팩 (못 받으면 exe 안에 든 것)

    static string VersionOf(string indexJson)
    {
        var m = Regex.Match(indexJson ?? "", "\"versionId\"\\s*:\\s*\"([^\"]*)\"");
        return m.Success ? m.Groups[1].Value : null;
    }
    static string VersionOfPack(byte[] mrpack)
    {
        using (var a = new System.IO.Compression.ZipArchive(new MemoryStream(mrpack)))
        using (var r = new StreamReader(a.GetEntry("modrinth.index.json").Open(), Encoding.UTF8))
            return VersionOf(r.ReadToEnd());
    }
    static byte[] EmbeddedPack() { using (var r = Res("pack.mrpack")) using (var m = new MemoryStream()) { r.CopyTo(m); return m.ToArray(); } }
    static string LatestVersion() { try { return VersionOfPack(latestPack ?? EmbeddedPack()); } catch { return null; } }

    /// 0 = 없음, 1 = 업데이트 필요, 2 = 최신
    static int FindPack()
    {
        var inst = FindInstance(false);
        if (inst == null) return 0;
        var idx = Path.Combine(PRISM_DIR, "instances", inst, "mrpack", "modrinth.index.json");
        var have = File.Exists(idx) ? VersionOf(File.ReadAllText(idx)) : null;
        var want = latestPack == null ? null : LatestVersion();   // 아직 못 받았으면 지금 깔린 걸 최신으로 봄
        return (want == null || have == want) && FindInstance(true) == inst ? 2 : 1;
    }

    /// 최신 모드팩 받기 (뒤에서 부름). 실패하거나 깨진 파일이면 그대로 두고 1분 뒤 다시
    static void FetchLatestPack()
    {
        try
        {
            var b = Get(PACK_URL, 60000);
            VersionOfPack(b);
            latestPack = b;
        }
        catch { }
    }

    static bool HasAccount()
    {
        var f = Path.Combine(PRISM_DIR, "accounts.json");
        return File.Exists(f) && Regex.IsMatch(File.ReadAllText(f), "\"type\"\\s*:\\s*\"MSA\"");
    }

    bool updShown = false;   // [업데이트] 안내를 이미 보여줬나
    void RefreshState()
    {
        int pack = HasPrism() ? FindPack() : 0;
        if (gameRunning) StylePlay("플레이중", false);
        else if (Launching()) StylePlay("켜는 중...", false);
        else if (launcherUpdate) StylePlay("업데이트", true);
        else StylePlay(pack == 0 ? "설치" : pack == 1 ? "업데이트" : "플레이", true);
        bool upd = play.Text == "업데이트";
        if (upd && !updShown && !waitPack) SetStatus("새 업데이트가 있어요! [업데이트]를 눌러주세요");
        updShown = upd;
        reinstall.Visible = pack > 0;
        if (waitPack && pack == 2) { waitPack = false; RestoreShader(false); SetStatus("모드팩 설치 완료! [플레이]를 누르면 바로 접속해요"); }
    }

    // Prism may update in place or import a new directory. Never guess the source
    // from sibling instances. Keep the snapshot outside Prism until the next play.
    static readonly string PendingOptions = Path.Combine(Path.GetDirectoryName(PRISM_DIR), "keep-options", "pending.txt");

    static void WriteOptions(string path, IEnumerable<string> lines)
    {
        Directory.CreateDirectory(Path.GetDirectoryName(path));
        var tmp = path + "." + Guid.NewGuid().ToString("N") + ".tmp";
        try
        {
            File.WriteAllLines(tmp, lines, new UTF8Encoding(false));
            if (File.Exists(path)) File.Replace(tmp, path, null);
            else File.Move(tmp, path);
        }
        finally { if (File.Exists(tmp)) File.Delete(tmp); }
    }

    static void SaveOptions()
    {
        var inst = FindInstance(false);
        if (inst == null || File.Exists(PendingOptions)) return;
        var src = Path.Combine(McDir(inst), "options.txt");
        if (!File.Exists(src)) return;
        var lines = File.ReadAllLines(src);
        if (lines.Length > 0) WriteOptions(PendingOptions, lines);
    }

    static void RestoreOptions(string inst)
    {
        if (!File.Exists(PendingOptions)) return;
        var dst = Path.Combine(McDir(inst), "options.txt");
        var lines = File.ReadAllLines(PendingOptions).ToList();
        if (lines.Count == 0) throw new IOException("설정 백업이 비어 있어요.");
        // Use the installed pack's lists when present, then let EnsurePacks
        // enable the required resources. Keep all personal settings verbatim.
        if (File.Exists(dst))
        {
            var current = File.ReadAllLines(dst);
            foreach (var key in new[] { "resourcePacks:", "incompatibleResourcePacks:" })
            {
                var value = current.FirstOrDefault(l => l.StartsWith(key, StringComparison.Ordinal));
                if (value == null) continue;
                lines.RemoveAll(l => l.StartsWith(key, StringComparison.Ordinal));
                lines.Add(value);
            }
        }
        WriteOptions(dst, lines);
    }

    // ----- 업데이트하면 모드팩에 든 iris.properties 가 고른 셰이더를 덮어써서, 누르기 직전 것을 보관해 뒀다가 되돌린다 -----
    static readonly string KEEP_DIR = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "JuruMarble", "keep-shader");

    static void SaveShader()
    {
        try
        {
            var inst = FindInstance(false);
            if (inst == null) return;
            var mc = McDir(inst);
            var iris = Path.Combine(mc, "config", "iris.properties");
            if (!File.Exists(iris)) return;
            Directory.CreateDirectory(KEEP_DIR);
            foreach (var f in Directory.GetFiles(KEEP_DIR)) File.Delete(f);
            var sp = Path.Combine(mc, "shaderpacks");
            if (Directory.Exists(sp))
                foreach (var f in Directory.GetFiles(sp, "*.txt")) File.Copy(f, Path.Combine(KEEP_DIR, Path.GetFileName(f)), true);   // 셰이더별 세부 설정
            File.Copy(iris, Path.Combine(KEEP_DIR, "iris.properties"), true);
        }
        catch { }
    }

    /// 보관해 둔 셰이더 설정을 되돌림. done = 되돌린 뒤 보관한 것을 지움 (게임을 켤 때)
    static void RestoreShader(bool done)
    {
        try
        {
            var keep = Path.Combine(KEEP_DIR, "iris.properties");
            var inst = FindInstance(false);
            if (inst == null || !File.Exists(keep)) return;
            var mc = McDir(inst);
            var sp = Path.Combine(mc, "shaderpacks");
            var m = Regex.Match(File.ReadAllText(keep), @"^shaderPack=(.*?)\s*$", RegexOptions.Multiline);
            var name = m.Success ? m.Groups[1].Value.Replace("\\", "") : "";
            // 쓰던 셰이더가 새 모드팩에서 빠졌으면 그냥 새 기본값으로
            if (name == "" || File.Exists(Path.Combine(sp, name)) || Directory.Exists(Path.Combine(sp, name)))
            {
                Directory.CreateDirectory(Path.Combine(mc, "config"));
                File.Copy(keep, Path.Combine(mc, "config", "iris.properties"), true);
            }
            if (Directory.Exists(sp))
                foreach (var f in Directory.GetFiles(KEEP_DIR, "*.txt"))
                {
                    var dst = Path.Combine(sp, Path.GetFileName(f));
                    if (!File.Exists(dst)) File.Copy(f, dst);
                }
            if (done) foreach (var f in Directory.GetFiles(KEEP_DIR)) File.Delete(f);
        }
        catch { }
    }

    static string McDir(string inst)
    {
        var d = Path.Combine(PRISM_DIR, "instances", inst, "minecraft");
        var alt = Path.Combine(PRISM_DIR, "instances", inst, ".minecraft");
        return Directory.Exists(d) || !Directory.Exists(alt) ? d : alt;
    }

    /// 우리 Prism 으로 켠 마크가 떠 있나. Prism 은 경로를 / 로 넘기고 instances/<이름>/natives 만 들어 있음
    static bool GameRunning()
    {
        try
        {
            if (Process.GetProcessesByName("javaw").Length + Process.GetProcessesByName("java").Length == 0) return false;
            using (var s = new System.Management.ManagementObjectSearcher("SELECT CommandLine FROM Win32_Process WHERE Name='javaw.exe' OR Name='java.exe'"))
                foreach (System.Management.ManagementObject o in s.Get())
                {
                    var cl = o["CommandLine"] as string;
                    if (cl != null && cl.Replace('\\', '/').IndexOf("/JuruMarble/PrismLauncher/instances/", StringComparison.OrdinalIgnoreCase) >= 0) return true;
                }
        }
        catch { }
        return false;
    }

    /// 모드팩에 든 리소스팩(Fresh Animations 등)을 켜고 순서(기본 아래, Player 확장 위)를 맞춘다. 다른 설정은 건드리지 않음.
    /// 반환: 고칠 게 있었으면 true
    static bool EnsurePacks(string inst, bool write)
    {
        var mc = McDir(inst);
        var rp = Path.Combine(mc, "resourcepacks");
        if (!Directory.Exists(rp)) return false;
        var ids = Directory.GetFiles(rp, "*.zip").Select(f => "file/" + Path.GetFileName(f))
            .OrderBy(n => n.Contains("Player") ? 1 : 0).ToList();
        if (ids.Count == 0) return false;
        var opt = Path.Combine(mc, "options.txt");
        var lines = File.Exists(opt) ? File.ReadAllLines(opt).ToList() : new List<string>();
        var cur = ReadList(lines, "resourcePacks:") ?? new List<string> { "vanilla" };
        // 우리 팩들은 빼고 → 맨 뒤(=가장 위)에 기본, 확장 순서로 다시 붙임
        var want = cur.Where(i => !ids.Contains(i)).Concat(ids).ToList();
        var inc = ReadList(lines, "incompatibleResourcePacks:") ?? new List<string>();
        var incWant = inc.Concat(ids.Where(i => !inc.Contains(i))).ToList();
        if (want.SequenceEqual(cur) && incWant.Count == inc.Count) return false;
        if (!write) return true;
        SetList(lines, "resourcePacks:", want);
        SetList(lines, "incompatibleResourcePacks:", incWant);
        WriteOptions(opt, lines);
        return true;
    }
    static List<string> ReadList(List<string> lines, string key)
    {
        var l = lines.FirstOrDefault(x => x.StartsWith(key));
        if (l == null) return null;
        return Regex.Matches(l.Substring(key.Length), "\"((?:[^\"\\\\]|\\\\.)*)\"").Cast<Match>().Select(m => m.Groups[1].Value).ToList();
    }

    static void SetList(List<string> lines, string key, List<string> vals)
    {
        var s = key + "[" + string.Join(",", vals.Select(v => "\"" + v + "\"").ToArray()) + "]";
        int i = lines.FindIndex(x => x.StartsWith(key));
        if (i >= 0) lines[i] = s; else lines.Add(s);
    }

    // ===== 버튼 =====
    void OnPlay()
    {
        if (busy || gameRunning || Launching()) return;
        if (launcherUpdate) { UpdateLauncher(); return; }
        if (!HasPrism()) { InstallPrism(); return; }
        if (FindPack() < 2) { InstallPack(); return; }
        var inst = FindInstance(false);
        try
        {
            // Older Prism instances may keep the previous pack's managed jar.
            var oldVoice = Path.Combine(McDir(inst), "mods", "voicechat-fabric-2.6.27+26.3.jar");
            if (File.Exists(oldVoice)) File.Delete(oldVoice);
            RestoreOptions(inst);
            EnsurePacks(inst, true);
            if (File.Exists(PendingOptions)) File.Delete(PendingOptions);
        }
        catch (Exception ex) { SetStatus("설정 복원 실패: " + ex.Message); return; }
        RestoreShader(true);
        Process.Start(PrismExe, "-l \"" + inst + "\" -s " + SERVER);
        if (HasAccount()) launchedAt = DateTime.Now;   // 처음 로그인할 땐 다시 눌러야 하니 안 잠금
        RefreshState();
        SetStatus(HasAccount() ? "게임 켜는 중... 잠시 후 서버에 자동 접속돼요"
                               : "처음 한 번만: Prism 창에서 마이크로소프트 계정 로그인 후 다시 [플레이]");
    }

    void InstallPrism()
    {
        busy = true; play.Enabled = false;
        SetStatus("게임 실행기(Prism) 내려받는 중... (약 40MB)");
        Task.Run(() =>
        {
            string err = null;
            try
            {
                var zip = Path.Combine(Path.GetTempPath(), "juru-prism.zip");
                using (var wc = new WebClient())
                {
                    wc.Headers[HttpRequestHeader.UserAgent] = "juru-marble-launcher";
                    wc.DownloadFile(PRISM_URL, zip);
                }
                BeginInvoke((Action)(() => SetStatus("게임 실행기 설치 중...")));
                Directory.CreateDirectory(PRISM_DIR);
                using (var a = System.IO.Compression.ZipFile.OpenRead(zip))
                    foreach (var e in a.Entries)
                    {
                        var dst = Path.GetFullPath(Path.Combine(PRISM_DIR, e.FullName));
                        if (!dst.StartsWith(PRISM_DIR, StringComparison.OrdinalIgnoreCase)) continue; // zip slip 방지
                        if (e.FullName.EndsWith("/")) { Directory.CreateDirectory(dst); continue; }
                        Directory.CreateDirectory(Path.GetDirectoryName(dst));
                        System.IO.Compression.ZipFileExtensions.ExtractToFile(e, dst, true);
                    }
                try { File.Delete(zip); } catch { }
                // 언어/테마/자바 자동 설치를 미리 정해서 첫 실행 마법사를 로그인 한 장만 남긴다
                var cfg = Path.Combine(PRISM_DIR, "prismlauncher.cfg");
                if (!File.Exists(cfg))
                    File.WriteAllText(cfg, "[General]\r\nConfigVersion=1.3\r\nLanguage=ko\r\nUseSystemLocale=false\r\nIconTheme=flat\r\nApplicationTheme=dark\r\nAutomaticJavaDownload=true\r\nAutomaticJavaSwitch=true\r\nUserAskedAboutAutomaticJavaDownload=true\r\n");
            }
            catch (Exception ex) { err = ex.Message; }
            BeginInvoke((Action)(() =>
            {
                busy = false; play.Enabled = true; RefreshState();
                if (HasPrism()) InstallPack();
                else SetStatus("설치 실패: " + (err ?? "알 수 없음"));
            }));
        });
    }

    void InstallPack()
    {
        if (!HasPrism()) { InstallPrism(); return; }
        try
        {
            var file = Path.Combine(Path.GetTempPath(), "주루마블.mrpack");
            File.WriteAllBytes(file, latestPack ?? EmbeddedPack());
            if (Launching() || GameRunning()) { SetStatus("게임을 끈 다음 다시 눌러주세요"); return; }
            SaveOptions();
            SaveShader();
            Process.Start(PrismExe, "-I \"" + file + "\"");
            waitPack = true;
            SetStatus(HasAccount() ? "Prism 창에서 [확인] (업데이트면 [기존 인스턴스 업데이트])를 눌러주세요"
                                   : "Prism 창: ① [Add Microsoft account]로 로그인 → [Finish]  ② [확인]");
        }
        catch (Exception ex) { SetStatus("오류: " + ex.Message); }
    }
}