const http = require('http');
const fs = require('fs');
const path = require('path');

const PORTS = [8080, 80, 3000];
const apkPath = path.join(__dirname, 'rideledger-release-signed.apk');

function requestHandler(req, res) {
    console.log(`[${new Date().toISOString()}] ${req.method} ${req.url} from ${req.socket.remoteAddress}`);

    if (req.url === '/' || req.url === '/index.html') {
        const stats = fs.existsSync(apkPath) ? fs.statSync(apkPath) : null;
        const sizeKb = stats ? Math.round(stats.size / 1024) : 0;
        const time = stats ? stats.mtime.toLocaleString() : 'N/A';
        res.writeHead(200, {
            'Content-Type': 'text/html; charset=utf-8',
            'Cache-Control': 'no-cache'
        });
        res.end(`<!DOCTYPE html>
<html>
<head>
    <meta charset="utf-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>RideLedger APK Download</title>
    <style>
        body { font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif; background: #0A1728; color: #FFFFFF; display: flex; align-items: center; justify-content: center; min-height: 100vh; margin: 0; padding: 16px; box-sizing: border-box; }
        .card { background: #10243A; border: 1px solid #1E3A5F; border-radius: 20px; padding: 28px 22px; max-width: 420px; width: 100%; text-align: center; box-shadow: 0 10px 30px rgba(0,0,0,0.5); }
        .logo { width: 56px; height: 56px; background: #CCFF00; border-radius: 28px; display: inline-flex; align-items: center; justify-content: center; font-weight: bold; font-size: 22px; color: #0A1728; margin-bottom: 12px; }
        h1 { font-size: 20px; margin: 0 0 6px 0; }
        p.sub { font-size: 13px; color: #94A3B8; margin: 0 0 18px 0; }
        .badge { background: #0D9488; color: #FFFFFF; display: inline-block; padding: 5px 14px; border-radius: 12px; font-size: 11px; font-weight: bold; margin-bottom: 18px; }
        .btn { display: block; background: #CCFF00; color: #0A1728; text-decoration: none; font-weight: bold; font-size: 16px; padding: 15px 20px; border-radius: 12px; margin-bottom: 16px; box-shadow: 0 4px 14px rgba(204,255,0,0.3); }
        .btn:hover { background: #b8e600; }
        .info { font-size: 12px; color: #94A3B8; line-height: 1.6; text-align: left; background: #0A1728; padding: 14px; border-radius: 10px; border: 1px solid #1E3A5F; margin-top: 14px; }
        .info strong { color: #FFFFFF; }
    </style>
</head>
<body>
    <div class="card">
        <div class="logo">RL</div>
        <h1>RideLedger APK Download</h1>
        <p class="sub">Ethiopian Taxi Financial Reconciliation Platform</p>
        <div class="badge">VERSION 1.0.0 (RELEASE SIGNED • ${sizeKb} KB)</div>
        <a class="btn" href="/rideledger-release-signed.apk">⬇️ Download & Install APK</a>
        <div class="info">
            • <strong>Updated:</strong> ${time}<br>
            • <strong>File size:</strong> ${sizeKb} KB<br>
            • <strong>Direct file:</strong> <a href="/rideledger-release-signed.apk" style="color:#CCFF00;">rideledger-release-signed.apk</a><br>
            • <strong>Installation:</strong> Tap download, open the APK file in Downloads, and tap <em>Install</em> or <em>Update</em>.
        </div>
    </div>
</body>
</html>`);
    } else if (req.url === '/download' || req.url === '/rideledger-release-signed.apk' || req.url === '/app-release.apk') {
        if (!fs.existsSync(apkPath)) {
            res.writeHead(404, { 'Content-Type': 'text/plain' });
            res.end('APK file not found. Please build the project first.');
            return;
        }
        const stat = fs.statSync(apkPath);
        res.writeHead(200, {
            'Content-Type': 'application/vnd.android.package-archive',
            'Content-Length': stat.size,
            'Content-Disposition': 'attachment; filename="rideledger-release-signed.apk"',
            'Cache-Control': 'no-cache'
        });
        fs.createReadStream(apkPath).pipe(res);
    } else if (req.url === '/ping' || req.url === '/health') {
        res.writeHead(200, { 'Content-Type': 'application/json' });
        res.end(JSON.stringify({ status: 'ok', serverTime: new Date().toISOString() }));
    } else {
        res.writeHead(404);
        res.end('Not Found');
    }
}

PORTS.forEach(port => {
    try {
        const s = http.createServer(requestHandler);
        s.listen(port, '0.0.0.0', () => {
            console.log(`APK download server listening on http://0.0.0.0:${port}`);
        });
        s.on('error', err => {
            console.warn(`Could not bind port ${port}: ${err.message}`);
        });
    } catch (e) {
        console.warn(`Exception binding port ${port}: ${e.message}`);
    }
});
