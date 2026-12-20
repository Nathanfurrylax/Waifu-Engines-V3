"""Tests unitaires du client bot Discord (vérifie les routes /api/v1/, validation et en-têtes JWT)."""

import unittest

from discord_bot.bot import BotApiConfig, DiscordApiClient


class TestDiscordBotClient(unittest.TestCase):
    def setUp(self) -> None:
        self.calls = []

        def fake_transport(method, url, headers, payload):
            self.calls.append((method, url, headers, payload))
            return {"ok": True}

        self.client = DiscordApiClient(
            BotApiConfig(base_url="http://localhost:8000"),
            transport=fake_transport,
        )

    def test_all_commands_target_api_v1_with_bearer_jwt(self) -> None:
        jwt = "token-test"
        self.client.recommendations(jwt)
        self.client.discover(jwt)
        self.client.favorites(jwt)
        self.client.favorite(jwt, "char-1")
        self.client.rate(jwt, "char-1", 9)
        self.client.feedback(jwt, "char-1", "like")
        self.client.character("rem")
        self.client.profile(jwt)
        self.client.link_account("PAIR123", "discord-42")

        self.assertEqual(len(self.calls), 9)
        self.assertEqual(self.calls[0][1], "http://localhost:8000/api/v1/recommendations")
        self.assertEqual(self.calls[0][2]["Authorization"], "Bearer token-test")
        self.assertEqual(self.calls[4][3], {"score": 9})
        self.assertEqual(self.calls[8][1], "http://localhost:8000/api/v1/auth/discord/verify-link")

    def test_invalid_rating_and_feedback_rejected_before_network(self) -> None:
        with self.assertRaises(ValueError):
            self.client.rate("jwt", "char-1", 11)
        with self.assertRaises(ValueError):
            self.client.feedback("jwt", "char-1", "invalid")
        self.assertEqual(len(self.calls), 0)


if __name__ == "__main__":
    unittest.main()
