import unittest

from index import handler


def run(attributes):
    event = handler({"request": {"userAttributes": attributes}, "response": {}}, None)
    details = event["response"]["claimsAndScopeOverrideDetails"]
    return details["accessTokenGeneration"]["claimsToAddOrOverride"]


class PreTokenGenerationTest(unittest.TestCase):
    def test_organization_admin(self):
        claims = run({
            "sub": "s1",
            "email": "k@exemple.org",
            "name": "Koffi",
            "custom:tenant_id": "t1",
            "custom:role": "ORGANIZATION_ADMIN",
        })
        self.assertEqual(claims, {
            "email": "k@exemple.org", "name": "Koffi", "tenant_id": "t1", "role": "ORGANIZATION_ADMIN",
        })

    def test_before_registration_no_tenant_nor_role(self):
        self.assertEqual(run({"email": "a@exemple.org"}), {"email": "a@exemple.org"})


if __name__ == "__main__":
    unittest.main()
