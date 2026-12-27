import os
import sys
import tempfile
import unittest
from pathlib import Path
from types import SimpleNamespace
from unittest.mock import Mock, patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import connector


class ConnectorSetupTests(unittest.TestCase):
    def test_local_account_setup_checks_registered_identity_before_mt5_login(self):
        credentials = {
            "accountId": 2,
            "accountLogin": "123456",
            "server": "Alpha-Demo",
            "password": "broker-password",
            "token": "connector-token",
            "broker": "Alpha",
        }
        sync_config = {
            "accountId": 2,
            "accountLogin": "123456",
            "server": "Alpha-Demo",
        }
        initialize = Mock(return_value=True)
        mt5 = SimpleNamespace(
            initialize=initialize,
            account_info=lambda: SimpleNamespace(login=123456, server="Alpha-Demo"),
            shutdown=lambda: None,
        )
        with (
            patch.dict(sys.modules, {"MetaTrader5": mt5}),
            patch("connector.api_request", return_value=sync_config) as api_request,
            patch("connector.load_connector_tokens", return_value={}),
            patch("connector.save_connector_tokens") as save_tokens,
        ):
            connector.configure_local_account("http://localhost:8081", credentials)

        api_request.assert_called_once_with(
            "http://localhost:8081",
            "/sync-config",
            token="connector-token",
        )
        initialize.assert_called_once_with(
            login=123456,
            password="broker-password",
            server="Alpha-Demo",
        )
        save_tokens.assert_called_once_with({
            "2": {
                **sync_config,
                "token": "connector-token",
                "password": "broker-password",
                "broker": "Alpha",
            }
        })

    def test_local_account_setup_rejects_mismatched_registered_server(self):
        credentials = {
            "accountId": 2,
            "accountLogin": "123456",
            "server": "Wrong-Server",
            "password": "broker-password",
            "token": "connector-token",
        }
        with (
            patch("connector.api_request", return_value={
                "accountId": 2,
                "accountLogin": "123456",
                "server": "Alpha-Demo",
            }),
            patch("connector.verify_mt5_credentials") as verify,
        ):
            with self.assertRaisesRegex(RuntimeError, "does not match"):
                connector.configure_local_account("http://localhost:8081", credentials)

        verify.assert_not_called()

    def test_companion_accepts_only_the_configured_origin_and_loopback_host(self):
        handler = type(
            "Handler",
            (),
            {
                "headers": {
                    "Origin": "http://localhost:5173",
                    "Host": "127.0.0.1:8765",
                }
            },
        )()
        with patch("connector.APP_ORIGIN", "http://localhost:5173"):
            self.assertTrue(connector.CompanionRequestHandler._origin_is_allowed(handler))

            handler.headers["Origin"] = "https://untrusted.example"
            self.assertFalse(connector.CompanionRequestHandler._origin_is_allowed(handler))

            handler.headers["Origin"] = "http://localhost:5173"
            handler.headers["Host"] = "untrusted.example:8765"
            self.assertFalse(connector.CompanionRequestHandler._origin_is_allowed(handler))

    def test_saved_account_tokens_take_precedence_over_environment_token(self):
        saved = {
            "2": {
                "accountId": 2,
                "accountLogin": "123456",
                "server": "FundingPips-Trial",
                "token": "fresh-saved-token",
            }
        }
        with (
            patch("connector.load_connector_tokens", return_value=saved),
            patch.dict(os.environ, {"TRADEIQ_CONNECTOR_TOKEN": "stale-inherited-token"}),
        ):
            self.assertEqual(connector.resolve_connector_tokens(None, "api"), saved)

    def test_match_uses_the_logged_in_account_login_and_server(self):
        account = type("Account", (), {"login": 456789, "server": "Alpha-Demo"})()
        connections = {
            "2": {
                "accountId": 2,
                "accountLogin": "123456",
                "server": "FundingPips-Trial",
                "token": "fundingpips-token",
            },
            "3": {
                "accountId": 3,
                "accountLogin": "456789",
                "server": "alpha-demo",
                "token": "alpha-token",
            },
        }
        self.assertEqual(
            connector.find_matching_connection(account, connections),
            connections["3"],
        )

    def test_match_returns_no_connection_for_an_unregistered_terminal_account(self):
        account = type("Account", (), {"login": 999999, "server": "Unknown"})()
        self.assertIsNone(
            connector.find_matching_connection(
                account,
                {
                    "2": {
                        "accountId": 2,
                        "accountLogin": "123456",
                        "server": "FundingPips-Trial",
                        "token": "fundingpips-token",
                    }
                },
            )
        )

    @unittest.skipUnless(os.name == "nt", "Windows DPAPI is required")
    def test_multiple_connector_tokens_round_trip_through_dpapi_storage(self):
        test_tokens = {
            "2": {
                "accountId": 2,
                "accountLogin": "123456",
                "server": "FundingPips-Trial",
                "token": "unit-test-token-one",
                "password": "local-broker-password",
                "broker": "FundingPips",
            },
            "3": {
                "accountId": 3,
                "accountLogin": "456789",
                "server": "Alpha-Demo",
                "token": "unit-test-token-two",
            },
        }
        with tempfile.TemporaryDirectory() as temp_dir:
            state_dir = Path(temp_dir)
            with (
                patch.object(connector, "STATE_DIR", state_dir),
                patch.object(connector, "TOKEN_FILE", state_dir / "connector-token.dpapi"),
            ):
                connector.save_connector_tokens(test_tokens)
                self.assertEqual(connector.load_connector_tokens("api"), test_tokens)
                self.assertNotEqual(
                    connector.TOKEN_FILE.read_bytes(),
                    b"unit-test-token-one",
                )

    @unittest.skipUnless(os.name == "nt", "Windows DPAPI is required")
    def test_legacy_single_token_is_migrated_using_sync_config_identity(self):
        token = "legacy-unit-test-token"
        sync_config = {
            "accountId": 2,
            "accountLogin": "123456",
            "server": "FundingPips-Trial",
        }
        with tempfile.TemporaryDirectory() as temp_dir:
            state_dir = Path(temp_dir)
            token_file = state_dir / "connector-token.dpapi"
            token_file.write_bytes(connector._protect_with_windows_dpapi(token.encode("utf-8")))
            with (
                patch.object(connector, "STATE_DIR", state_dir),
                patch.object(connector, "TOKEN_FILE", token_file),
                patch("connector.api_request", return_value=sync_config),
            ):
                migrated = connector.load_connector_tokens("http://localhost:8081")

            self.assertEqual(migrated["2"]["token"], token)
            self.assertEqual(migrated["2"]["accountLogin"], "123456")

    @unittest.skipUnless(os.name == "nt", "Windows Task Scheduler is required")
    def test_install_autostart_writes_user_startup_launcher_and_starts_it(self):
        with tempfile.TemporaryDirectory() as temp_dir:
            startup_dir = Path(temp_dir)
            startup_script = startup_dir / "TradeIQ-MT5-Connector.vbs"
            with (
                patch.object(connector, "STARTUP_DIR", startup_dir),
                patch.object(connector, "STARTUP_SCRIPT", startup_script),
                patch("connector.subprocess.Popen") as popen,
            ):
                connector.install_autostart("http://localhost:8081")

            launcher = startup_script.read_text(encoding="utf-8")
            self.assertIn("connector.py", launcher)
            self.assertIn("--background", launcher)
            self.assertIn("http://localhost:8081", launcher)
            popen.assert_called_once_with(["wscript.exe", str(startup_script)])


if __name__ == "__main__":
    unittest.main()
