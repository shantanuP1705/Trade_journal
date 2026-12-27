# MT5 Python Connector

The connector reads trade data from a running MetaTrader 5 terminal. It never sends broker credentials to TradeIQ. The terminal must be logged into the same MT5 account registered in TradeIQ.

## One-time companion install (Windows)

Install the local companion dependency and start it once for the current Windows user:

```powershell
py -m pip install -r requirements.txt
py .\connector.py install-companion
```

The companion runs on `127.0.0.1:8765` and starts automatically at Windows sign-in. In TradeIQ, open **Trading Accounts**, select `MT5`, and enter the broker/company, account login, password, server, and account details. TradeIQ registers the account, then sends the connector token and broker credentials directly to the local companion. The companion verifies the MT5 login and stores the connector token and password encrypted with Windows DPAPI for the current Windows user.

The broker password is not included in TradeIQ API requests or stored on TradeIQ servers. Keep MT5 available and signed in to the same Windows user; the companion can start or switch the terminal to the configured MT5 login to sync trades.

For a deployed TradeIQ web origin other than `http://localhost:5173`, set `TRADEIQ_APP_ORIGIN` to the exact origin before installing the companion. This restricts which web page can send account setup requests to the local service:

```powershell
$env:TRADEIQ_APP_ORIGIN = "https://app.example.com"
py .\connector.py install-companion
```

Set `TRADEIQ_API_URL` if the backend is not at `http://localhost:8081`.

## Add or reconnect an MT5 account

Add each account in the TradeIQ account form. The companion verifies the provided login against the registered TradeIQ account before saving it. To repair the Windows Startup launcher without rotating account tokens:

```powershell
py .\connector.py enable-autostart
```

Background logs are written to `%LOCALAPPDATA%\TradeIQ\mt5-connector\connector.log` and rotate automatically. To watch them:

```powershell
Get-Content "$env:LOCALAPPDATA\TradeIQ\mt5-connector\connector.log" -Wait
```

The connector retries sync failures at the next interval. Set `TRADEIQ_API_URL` or pass `--api-url` if the backend is not at `http://localhost:8081`.

Run the local setup checks with:

```powershell
py -m unittest discover -s tests
```

## Remove local auto-start

```powershell
py .\connector.py uninstall-autostart
```

This removes the Startup launcher and all locally saved account tokens. It does not revoke the server-side connections; revoke each separately with `DELETE /api/v1/connector/connections/{connectionId}` using a TradeIQ user access token.

## Security and sync behavior

- Connector tokens are account-bound and stored server-side only as SHA-256 hashes. The local token registry and broker passwords are encrypted using Windows DPAPI and can be decrypted only by the same Windows user.
- The local companion binds only to loopback and accepts setup requests only from the configured TradeIQ web origin. It does not expose a public-network listener.
- The sync sends account snapshots, overlap-window deal batches, and full open-position snapshots every 60 seconds by default.
- Deal ticket deduplication makes overlapping history windows safe to resend.
- MT5 closing deals are normalized into closed journal trades by position identifier and closing deal. Partial closes become separate trades; scale-ins use weighted average entry prices; reversals are handled.
- The initial sync looks back 30 days. Later requests replay from the saved cursor with a 120-second overlap.
- Open-position snapshots are stored by the backend but are not yet displayed in the TradeIQ UI.
