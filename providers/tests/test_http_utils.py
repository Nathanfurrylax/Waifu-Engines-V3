import unittest
from unittest.mock import MagicMock, patch

from providers.adapters.http_utils import http_get_json, http_post_json


class TestHttpUtils(unittest.TestCase):
    def test_rejects_non_https_urls(self) -> None:
        for request in (
            lambda: http_get_json("file:///etc/passwd"),
            lambda: http_post_json("http://example.com", {}),
        ):
            with self.subTest(request=request), self.assertRaises(ValueError):
                request()

    def test_rejects_non_object_json_responses(self) -> None:
        response = MagicMock()
        response.__enter__.return_value = response
        response.read.return_value = b"[]"
        with patch("providers.adapters.http_utils.urlopen", return_value=response):
            with self.assertRaisesRegex(RuntimeError, "doit être un objet"):
                http_get_json("https://example.com/api")


if __name__ == "__main__":
    unittest.main()
