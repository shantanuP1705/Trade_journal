import argparse
import ctypes
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
import json
import logging
from logging.handlers import RotatingFileHandler
import os
import subprocess
import sys
import threading
import time
from datetime import datetime, timezone
from pathlib import Path
from urllib.error import HTTPError, URLError
from urllib.request import Request, urlopen
from ctypes import wintypes


API_PREFIX = "/api/v1/connector"
MAX_DEALS_PER_BATCH = 1000
STATE_DIR = Path(os.environ.get("LOCALAPPDATA", Path.home() / "AppData" / "Local")) / "TradeIQ" / "mt5-connector"
TOKEN_FILE = STATE_DIR / "connector-token.dpapi"
LOG_FILE = STATE_DIR / "connector.log"
STARTUP_DIR = Path(os.environ.get("APPDATA", Path.home() / "AppData" / "Roaming")) / "Microsoft" / "Windows" / "Start Menu" / "Programs" / "Startup"
STARTUP_SCRIPT = STARTUP_DIR / "TradeIQ-MT5-Connector.vbs"
CRYPTPROTECT_UI_FORBIDDEN = 0x1
COMPANION_HOST = "127.0.0.1"
COMPANION_PORT = 8765
APP_ORIGIN = os.environ.get("TRADEIQ_APP_ORIGIN", "http://localhost:5173")
COMPANION_API_URL = os.environ.get("TRADEIQ_API_URL", "http://localhost:8081")
MT5_LOCK = threading.Lock()


class DataBlob(ctypes.Structure):
    _fields_ = [
        ("cbData", wintypes.DWORD),
        ("pbData", ctypes.POINTER(ctypes.c_ubyte)),
    ]


def api_request(base_url, path, method="GET", token=None, bearer=None, payload=None):
    headers = {"Accept": "application/json"}
    if token:
        headers["X-Connector-Token"] = token
    if bearer:
        headers["Authorization"] = f"Bearer {bearer}"
    body = None
    if payload is not None:
        headers["Content-Type"] = "application/json"
        body = json.dumps(payload, separators=(",", ":")).encode("utf-8")
    request = Request(
        base_url.rstrip("/") + API_PREFIX + path,
        data=body,
        headers=headers,
        method=method,
    )
    try:
        with urlopen(request, timeout=30) as response:
            result = json.loads(response.read().decode("utf-8"))
    except HTTPError as exc:
        details = exc.read().decode("utf-8", errors="replace")
        raise RuntimeError(f"TradeIQ API returned HTTP {exc.code}: {details}") from exc
    except URLError as exc:
        raise RuntimeError(f"Could not reach TradeIQ API: {exc.reason}") from exc
    if not result.get("success"):
        raise RuntimeError(f"TradeIQ API request failed: {result.get('error')}")
    return result.get("data")


def register_connection(base_url, user_access_token, account_id):
    return api_request(
        base_url,
        "/register",
        method="POST",
        bearer=user_access_token,
        payload={"accountId": account_id},
    )


def _token_blob(data):
    buffer = ctypes.create_string_buffer(data, len(data))
    blob = DataBlob(
        len(data),
        ctypes.cast(buffer, ctypes.POINTER(ctypes.c_ubyte)),
    )
    return blob, buffer


def _protect_with_windows_dpapi(data):
    if os.name != "nt":
        raise RuntimeError("Secure connector setup is available on Windows only")

    crypt32 = ctypes.WinDLL("crypt32", use_last_error=True)
    kernel32 = ctypes.WinDLL("kernel32", use_last_error=True)
    protect = crypt32.CryptProtectData
    protect.argtypes = [
        ctypes.POINTER(DataBlob),
        wintypes.LPCWSTR,
        ctypes.POINTER(DataBlob),
        ctypes.c_void_p,
        ctypes.c_void_p,
        wintypes.DWORD,
        ctypes.POINTER(DataBlob),
    ]
    protect.restype = wintypes.BOOL
    kernel32.LocalFree.argtypes = [ctypes.c_void_p]
    kernel32.LocalFree.restype = ctypes.c_void_p

    source, source_buffer = _token_blob(data)
    encrypted = DataBlob()
    if not protect(
        ctypes.byref(source),
        "TradeIQ MT5 connector credentials",
        None,
        None,
        None,
        CRYPTPROTECT_UI_FORBIDDEN,
        ctypes.byref(encrypted),
    ):
        raise ctypes.WinError(ctypes.get_last_error())
    try:
        return ctypes.string_at(encrypted.pbData, encrypted.cbData)
    finally:
        kernel32.LocalFree(encrypted.pbData)
        del source_buffer


def _unprotect_with_windows_dpapi(data):
    if os.name != "nt":
        raise RuntimeError("Secure connector setup is available on Windows only")

    crypt32 = ctypes.WinDLL("crypt32", use_last_error=True)
    kernel32 = ctypes.WinDLL("kernel32", use_last_error=True)
    unprotect = crypt32.CryptUnprotectData
    unprotect.argtypes = [
        ctypes.POINTER(DataBlob),
        ctypes.c_void_p,
        ctypes.POINTER(DataBlob),
        ctypes.c_void_p,
        ctypes.c_void_p,
        wintypes.DWORD,
        ctypes.POINTER(DataBlob),
    ]
    unprotect.restype = wintypes.BOOL
    kernel32.LocalFree.argtypes = [ctypes.c_void_p]
    kernel32.LocalFree.restype = ctypes.c_void_p

    encrypted, encrypted_buffer = _token_blob(data)
    decrypted = DataBlob()
    if not unprotect(
        ctypes.byref(encrypted),
        None,
        None,
        None,
        None,
        CRYPTPROTECT_UI_FORBIDDEN,
        ctypes.byref(decrypted),
    ):
        raise ctypes.WinError(ctypes.get_last_error())
    try:
        return ctypes.string_at(decrypted.pbData, decrypted.cbData)
    finally:
        kernel32.LocalFree(decrypted.pbData)
        del encrypted_buffer


def _connection_record(config, token):
    try:
        account_id = int(config["accountId"])
        account_login = config["accountLogin"]
        server = config["server"]
    except (KeyError, TypeError, ValueError) as exc:
        raise RuntimeError("Connector sync config did not include account identity") from exc
    if not isinstance(account_login, str) or not isinstance(server, str):
        raise RuntimeError("Connector sync config did not include account identity")
    account_login = account_login.strip()
    server = server.strip()
    if not account_login or not server or not token:
        raise RuntimeError("Connector sync config did not include account identity")
    record = {
        "accountId": account_id,
        "accountLogin": account_login,
        "server": server,
        "token": token,
    }
    password = config.get("password")
    if password is not None:
        if not isinstance(password, str) or not password:
            raise RuntimeError("Saved connector account contains an invalid password")
        record["password"] = password
    return record


def verify_mt5_credentials(account_login, password, server):
    try:
        import MetaTrader5 as mt5
    except ImportError as exc:
        raise RuntimeError(
            "The local MT5 companion is missing the MetaTrader5 package; reinstall the companion dependencies."
        ) from exc

    with MT5_LOCK:
        try:
            if not mt5.initialize(login=int(account_login), password=password, server=server):
                raise RuntimeError(f"Could not log in to the MT5 account: {mt5.last_error()}")
            account = mt5.account_info()
            if account is None:
                raise RuntimeError(f"MT5 account info unavailable: {mt5.last_error()}")
            if str(account.login).strip() != account_login or account.server.strip().casefold() != server.casefold():
                raise RuntimeError("The MT5 terminal connected to a different account or server")
        finally:
            mt5.shutdown()


def configure_local_account(base_url, payload):
    try:
        account_id = int(payload["accountId"])
        account_login = str(payload["accountLogin"]).strip()
        server = str(payload["server"]).strip()
        password = payload["password"]
        token = payload["token"]
    except (KeyError, TypeError, ValueError) as exc:
        raise RuntimeError("MT5 account setup is missing required fields") from exc
    if (
        account_id <= 0
        or not account_login.isdecimal()
        or not server
        or not isinstance(password, str)
        or not password
        or not isinstance(token, str)
        or not token
    ):
        raise RuntimeError("MT5 account setup contains invalid account details")

    config = api_request(base_url, "/sync-config", token=token)
    record = _connection_record(config, token)
    if (
        record["accountId"] != account_id
        or record["accountLogin"] != account_login
        or record["server"].casefold() != server.casefold()
    ):
        raise RuntimeError("The TradeIQ account does not match the MT5 login and server")

    verify_mt5_credentials(account_login, password, server)
    record["password"] = password
    broker = payload.get("broker")
    if isinstance(broker, str) and broker.strip():
        record["broker"] = broker.strip()
    connections = load_connector_tokens(base_url)
    connections[str(account_id)] = record
    save_connector_tokens(connections)


def save_connector_tokens(accounts):
    STATE_DIR.mkdir(parents=True, exist_ok=True)
    plaintext = json.dumps({"version": 1, "accounts": accounts}, separators=(",", ":")).encode("utf-8")
    encrypted = _protect_with_windows_dpapi(plaintext)
    temporary_file = TOKEN_FILE.with_suffix(".tmp")
    temporary_file.write_bytes(encrypted)
    os.replace(temporary_file, TOKEN_FILE)


def load_connector_tokens(base_url):
    if not TOKEN_FILE.exists():
        return {}
    try:
        plaintext = _unprotect_with_windows_dpapi(TOKEN_FILE.read_bytes()).decode("utf-8")
    except (OSError, UnicodeDecodeError) as exc:
        raise RuntimeError(
            "Could not read the saved connector tokens. Run setup again under the same Windows account."
        ) from exc

    try:
        store = json.loads(plaintext)
    except json.JSONDecodeError:
        legacy_token = plaintext
        config = api_request(base_url, "/sync-config", token=legacy_token)
        record = _connection_record(config, legacy_token)
        accounts = {str(record["accountId"]): record}
        save_connector_tokens(accounts)
        return accounts

    if (
        not isinstance(store, dict)
        or store.get("version") != 1
        or not isinstance(store.get("accounts"), dict)
    ):
        raise RuntimeError("Saved connector token store has an unsupported format")
    accounts = {}
    for key, connection in store["accounts"].items():
        if not isinstance(connection, dict) or not isinstance(connection.get("token"), str):
            raise RuntimeError("Saved connector token store contains an invalid account record")
        record = _connection_record(connection, connection["token"])
        broker = connection.get("broker")
        if isinstance(broker, str) and broker.strip():
            record["broker"] = broker.strip()
        if str(record["accountId"]) != key:
            raise RuntimeError("Saved connector token store contains a mismatched account ID")
        accounts[key] = record
    return accounts


def resolve_connector_tokens(explicit_token, base_url):
    if explicit_token:
        config = api_request(base_url, "/sync-config", token=explicit_token)
        record = _connection_record(config, explicit_token)
        return {str(record["accountId"]): record}
    saved_tokens = load_connector_tokens(base_url)
    if saved_tokens:
        return saved_tokens
    environment_token = os.environ.get("TRADEIQ_CONNECTOR_TOKEN")
    if environment_token:
        config = api_request(base_url, "/sync-config", token=environment_token)
        record = _connection_record(config, environment_token)
        return {str(record["accountId"]): record}
    return {}


class CompanionRequestHandler(BaseHTTPRequestHandler):
    def log_message(self, _format_string, *_args):
        del _format_string, _args
        return

    def _origin_is_allowed(self):
        return (
            self.headers.get("Origin") == APP_ORIGIN
            and self.headers.get("Host", "").casefold()
            == f"{COMPANION_HOST}:{COMPANION_PORT}".casefold()
        )

    def _send_json(self, status, payload):
        body = json.dumps(payload, separators=(",", ":")).encode("utf-8")
        self.send_response(status)
        if self.headers.get("Origin") == APP_ORIGIN:
            self.send_header("Access-Control-Allow-Origin", APP_ORIGIN)
            self.send_header("Access-Control-Allow-Private-Network", "true")
            self.send_header("Vary", "Origin")
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def do_OPTIONS(self):
        if not self._origin_is_allowed():
            self.send_error(403)
            return
        self.send_response(204)
        self.send_header("Access-Control-Allow-Origin", APP_ORIGIN)
        self.send_header("Access-Control-Allow-Methods", "GET, POST, OPTIONS")
        self.send_header("Access-Control-Allow-Headers", "Content-Type")
        self.send_header("Access-Control-Allow-Private-Network", "true")
        self.send_header("Vary", "Origin")
        self.end_headers()

    def do_GET(self):
        if not self._origin_is_allowed():
            self.send_error(403)
            return
        if self.path != "/health":
            self._send_json(404, {"error": "Not found"})
            return
        self._send_json(200, {"ready": True})

    def do_POST(self):
        if not self._origin_is_allowed():
            self.send_error(403)
            return
        if self.path != "/connect":
            self._send_json(404, {"error": "Not found"})
            return
        try:
            content_length = int(self.headers.get("Content-Length", "0"))
            if content_length <= 0 or content_length > 16_384:
                raise RuntimeError("Invalid MT5 setup request size")
            payload = json.loads(self.rfile.read(content_length).decode("utf-8"))
            if not isinstance(payload, dict):
                raise RuntimeError("Invalid MT5 setup request")
            configure_local_account(
                COMPANION_API_URL,
                payload,
            )
        except (RuntimeError, ValueError, UnicodeDecodeError, json.JSONDecodeError) as exc:
            self._send_json(400, {"error": str(exc)})
            return
        self._send_json(200, {"connected": True})


def start_companion_server(base_url):
    global COMPANION_API_URL
    if os.name != "nt":
        raise RuntimeError("The local MT5 companion is available on Windows only")
    COMPANION_API_URL = base_url
    server = ThreadingHTTPServer((COMPANION_HOST, COMPANION_PORT), CompanionRequestHandler)
    thread = threading.Thread(target=server.serve_forever, name="tradeiq-mt5-companion", daemon=True)
    thread.start()
    return server


def find_matching_connection(account, connections):
    login = str(account.login).strip()
    server = str(account.server).strip().casefold()
    matches = [
        connection
        for connection in connections.values()
        if str(connection["accountLogin"]).strip() == login
        and str(connection["server"]).strip().casefold() == server
    ]
    if len(matches) > 1:
        raise RuntimeError("More than one saved connector token matches the active MT5 account")
    return matches[0] if matches else None


def acquire_single_instance():
    if os.name != "nt":
        return object()
    kernel32 = ctypes.WinDLL("kernel32", use_last_error=True)
    create_mutex = kernel32.CreateMutexW
    create_mutex.argtypes = [ctypes.c_void_p, wintypes.BOOL, wintypes.LPCWSTR]
    create_mutex.restype = wintypes.HANDLE
    ctypes.set_last_error(0)
    handle = create_mutex(None, False, "Local\\TradeIQ-MT5-Connector")
    if not handle:
        raise ctypes.WinError(ctypes.get_last_error())
    if ctypes.get_last_error() == 183:
        kernel32.CloseHandle(handle)
        return None
    return handle


def remove_autostart():
    if os.name != "nt":
        raise RuntimeError("Windows auto-start is available on Windows only")
    STARTUP_SCRIPT.unlink(missing_ok=True)
    TOKEN_FILE.unlink(missing_ok=True)


def install_autostart(base_url):
    if os.name != "nt":
        raise RuntimeError("Windows auto-start is available on Windows only")
    STARTUP_DIR.mkdir(parents=True, exist_ok=True)
    python_executable = Path(sys.executable)
    pythonw_executable = python_executable.with_name("pythonw.exe")
    launcher = pythonw_executable if pythonw_executable.exists() else python_executable
    command = subprocess.list2cmdline([
        str(launcher),
        str(Path(__file__).resolve()),
        "--api-url",
        base_url,
        "--app-origin",
        APP_ORIGIN,
        "run",
        "--background",
    ])
    escaped_command = command.replace('"', '""')
    STARTUP_SCRIPT.write_text(
        'Set shell = CreateObject("WScript.Shell")\n'
        f'shell.Run "{escaped_command}", 0, False\n',
        encoding="utf-8",
    )
    try:
        subprocess.Popen(["wscript.exe", str(STARTUP_SCRIPT)])
    except OSError as exc:
        raise RuntimeError(
            "The Startup launcher was installed but could not be started now; log off and back in to start it."
        ) from exc


def configure_background_logging():
    STATE_DIR.mkdir(parents=True, exist_ok=True)
    handler = RotatingFileHandler(LOG_FILE, maxBytes=1_000_000, backupCount=3, encoding="utf-8")
    logging.basicConfig(
        handlers=[handler],
        level=logging.INFO,
        format="%(asctime)s %(levelname)s %(message)s",
        force=True,
    )


def utc_iso(timestamp):
    return datetime.fromtimestamp(timestamp, timezone.utc).isoformat(timespec="seconds").replace("+00:00", "Z")


def parse_iso(value):
    return datetime.fromisoformat(value.replace("Z", "+00:00")).astimezone(timezone.utc)


def side_name(mt5, deal_type):
    if deal_type == mt5.DEAL_TYPE_BUY:
        return "BUY"
    if deal_type == mt5.DEAL_TYPE_SELL:
        return "SELL"
    return None


def entry_name(mt5, entry):
    entries = {
        mt5.DEAL_ENTRY_IN: "IN",
        mt5.DEAL_ENTRY_OUT: "OUT",
        mt5.DEAL_ENTRY_INOUT: "INOUT",
        mt5.DEAL_ENTRY_OUT_BY: "OUT_BY",
    }
    return entries.get(entry)


def map_deal(mt5, deal):
    side = side_name(mt5, deal.type)
    entry = entry_name(mt5, deal.entry)
    if side is None or entry is None or not deal.position_id or not deal.order:
        return None
    return {
        "ticket": int(deal.ticket),
        "orderTicket": int(deal.order),
        "positionId": int(deal.position_id),
        "symbol": deal.symbol,
        "side": side,
        "entryType": entry,
        "volume": deal.volume,
        "price": deal.price,
        "dealTime": utc_iso(deal.time),
        "profit": deal.profit,
        "commission": deal.commission,
        "swap": deal.swap,
        "comment": deal.comment or None,
    }


def map_position(mt5, position, now):
    side = "BUY" if position.type == mt5.POSITION_TYPE_BUY else "SELL"
    return {
        "ticket": int(position.ticket),
        "positionId": int(getattr(position, "identifier", position.ticket)),
        "symbol": position.symbol,
        "side": side,
        "volume": position.volume,
        "priceOpen": position.price_open,
        "priceCurrent": position.price_current,
        "profit": position.profit,
        "swap": position.swap,
        "openedAt": utc_iso(position.time),
        "updatedAt": utc_iso(getattr(position, "time_update", now)),
    }


def send_deal_batches(base_url, token, deals, window_end):
    deals.sort(key=lambda deal: (deal["dealTime"], deal["ticket"]))
    for offset in range(0, len(deals), MAX_DEALS_PER_BATCH):
        batch = deals[offset : offset + MAX_DEALS_PER_BATCH]
        api_request(
            base_url,
            "/deals/batch",
            method="POST",
            token=token,
            payload={"windowEnd": batch[-1]["dealTime"], "deals": batch},
        )
    api_request(
        base_url,
        "/deals/batch",
        method="POST",
        token=token,
        payload={"windowEnd": window_end, "deals": []},
    )


def sync_once(mt5, base_url, token, account):
    api_request(base_url, "/heartbeat", method="POST", token=token, payload={})
    api_request(
        base_url,
        "/account-snapshot",
        method="POST",
        token=token,
        payload={
            "accountLogin": str(account.login),
            "server": account.server,
            "balance": account.balance,
            "equity": account.equity,
            "currency": account.currency,
        },
    )

    config = api_request(base_url, "/sync-config", token=token)
    start = parse_iso(config["replayFrom"])
    end = parse_iso(config["windowEnd"])
    history = mt5.history_deals_get(start, end)
    if history is None:
        raise RuntimeError(f"MT5 deal history unavailable: {mt5.last_error()}")
    deals = [mapped for deal in history if (mapped := map_deal(mt5, deal)) is not None]
    send_deal_batches(base_url, token, deals, config["windowEnd"])

    positions = mt5.positions_get()
    if positions is None:
        raise RuntimeError(f"MT5 positions unavailable: {mt5.last_error()}")
    now = int(time.time())
    snapshot = [map_position(mt5, position, now) for position in positions]
    api_request(
        base_url,
        "/positions/snapshot",
        method="PUT",
        token=token,
        payload={"positions": snapshot},
    )


def run_connector(base_url, token, interval_seconds, background=False):
    if background:
        configure_background_logging()
    logger = logging.getLogger("tradeiq.connector")
    instance_handle = acquire_single_instance()
    if instance_handle is None:
        logger.info("Another connector process is already active; exiting this instance")
        return
    try:
        import MetaTrader5 as mt5
    except ImportError as exc:
        if background:
            logger.exception("MetaTrader5 package is unavailable")
        raise RuntimeError(
            "Install the MetaTrader5 Python package in the Windows environment running the MT5 terminal"
        ) from exc

    companion_server = start_companion_server(base_url)
    try:
        while True:
            try:
                connections = resolve_connector_tokens(token, base_url)
                if not connections:
                    if background:
                        logger.info("No MT5 accounts configured; waiting for setup from TradeIQ.")
                    time.sleep(interval_seconds)
                    continue
                for account_key, connection in connections.items():
                    try:
                        with MT5_LOCK:
                            if connection.get("password"):
                                initialized = mt5.initialize(
                                    login=int(connection["accountLogin"]),
                                    password=connection["password"],
                                    server=connection["server"],
                                )
                            else:
                                initialized = mt5.initialize()
                            if not initialized:
                                raise RuntimeError(f"Could not connect to MT5: {mt5.last_error()}")
                            account = mt5.account_info()
                            if account is None:
                                raise RuntimeError(f"MT5 account info unavailable: {mt5.last_error()}")
                            matched = find_matching_connection(account, {account_key: connection})
                            if matched is None:
                                raise RuntimeError(
                                    "The MT5 terminal account does not match the configured TradeIQ account"
                                )
                            sync_once(mt5, base_url, connection["token"], account)
                        if background:
                            logger.info("Synchronization completed for account %s", account_key)
                    except Exception:
                        if background:
                            logger.exception(
                                "Synchronization failed for account %s; retrying after the configured interval",
                                account_key,
                            )
                        else:
                            print(
                                f"Synchronization failed for account {account_key}; retrying after the configured interval.",
                                file=sys.stderr,
                            )
                    finally:
                        mt5.shutdown()
            except Exception:
                if background:
                    logger.exception("Synchronization attempt failed; retrying after the configured interval")
                else:
                    print(
                        "Synchronization attempt failed; retrying after the configured interval.",
                        file=sys.stderr,
                    )
            time.sleep(interval_seconds)
    finally:
        companion_server.shutdown()
        companion_server.server_close()
        mt5.shutdown()


def main():
    parser = argparse.ArgumentParser(description="Synchronize a running MetaTrader 5 terminal with TradeIQ")
    parser.add_argument("--api-url", default=os.environ.get("TRADEIQ_API_URL", "http://localhost:8081"))
    parser.add_argument("--app-origin", default=os.environ.get("TRADEIQ_APP_ORIGIN", "http://localhost:5173"))
    subparsers = parser.add_subparsers(dest="command", required=True)

    register = subparsers.add_parser("register", help="Create or rotate an account-bound connector token")
    register.add_argument("--account-id", type=int, required=True)
    register.add_argument("--user-token", default=os.environ.get("TRADEIQ_USER_ACCESS_TOKEN"))

    setup = subparsers.add_parser(
        "setup",
        help="Register once, securely save the connector token, and enable Windows auto-start",
    )
    setup.add_argument("--account-id", type=int, required=True)
    setup.add_argument("--user-token", default=os.environ.get("TRADEIQ_USER_ACCESS_TOKEN"))

    run = subparsers.add_parser("run", help="Start periodic MT5 synchronization")
    run.add_argument("--token")
    run.add_argument("--interval", type=int, default=60)
    run.add_argument("--background", action="store_true")

    subparsers.add_parser(
        "install-companion",
        help="Install the local Windows companion and enable it at Windows sign-in",
    )
    subparsers.add_parser(
        "enable-autostart",
        help="Install and start auto-sync using the connector token saved by setup",
    )
    subparsers.add_parser("uninstall-autostart", help="Remove Windows auto-start and the locally saved token")

    args = parser.parse_args()
    global APP_ORIGIN
    APP_ORIGIN = args.app_origin
    try:
        if args.command in {"register", "setup"}:
            if not args.user_token:
                parser.error("Provide --user-token or set TRADEIQ_USER_ACCESS_TOKEN")
            if args.command == "setup" and os.name != "nt":
                raise RuntimeError("The one-time secure setup is available on Windows only")
            connector_tokens = load_connector_tokens(args.api_url) if args.command == "setup" else {}
            result = register_connection(args.api_url, args.user_token, args.account_id)
            if args.command == "register":
                print("Store this connector token securely; it will not be shown again:")
                print(result["token"])
                return
            account_id = int(result["accountId"])
            if account_id != args.account_id:
                raise RuntimeError("Registered connector token was issued for a different TradeIQ account")
            existing_connection = connector_tokens.get(str(account_id), {})
            connection_record = {
                "accountId": account_id,
                "accountLogin": result["accountLogin"],
                "server": result["server"],
                "token": result["token"],
            }
            for key in ("password", "broker"):
                if key in existing_connection:
                    connection_record[key] = existing_connection[key]
            connector_tokens[str(account_id)] = connection_record
            save_connector_tokens(connector_tokens)
            install_autostart(args.api_url)
            print(
                f"Connector configured for TradeIQ account {account_id}; token is protected for this Windows user."
            )
            print(f"Connection ID: {result['connectionId']}")
            print(f"Registered account: {result['accountLogin']} on {result['server']}")
            print("User Startup launcher was installed and sync was started.")
            print(f"Background logs: {LOG_FILE}")
            return
        if args.command == "install-companion":
            if os.name != "nt":
                raise RuntimeError("The local MT5 companion is available on Windows only")
            load_connector_tokens(args.api_url)
            install_autostart(args.api_url)
            print("Local MT5 companion installed and started for this Windows user.")
            print(f"Logs: {LOG_FILE}")
            return
        if args.command == "enable-autostart":
            load_connector_tokens(args.api_url)
            install_autostart(args.api_url)
            print("User Startup launcher was installed and the local companion was started.")
            print(f"Background logs: {LOG_FILE}")
            return
        if args.command == "uninstall-autostart":
            remove_autostart()
            print("Auto-start task and local token removed; revoke the account connection separately in TradeIQ.")
            return
        if args.command == "run":
            if args.interval < 5:
                parser.error("--interval must be at least 5 seconds")
            run_connector(args.api_url, args.token, args.interval, args.background)
    except (RuntimeError, KeyboardInterrupt) as exc:
        if args.command == "run" and args.background:
            logging.exception("Connector stopped")
        else:
            print(str(exc), file=sys.stderr)
        sys.exit(1)


if __name__ == "__main__":
    main()
