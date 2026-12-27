# reset-second-factor.ps1
# Way back in for an administrator who lost both the phone and the recovery codes, the super admin
# above all (the others are reset by him from the admin page):
#
#   .\docker\postgres\reset-second-factor.ps1 -Username admin@unijourney.test
#
# It deletes the second factor of the account: at the next sign-in, after the password, the
# administrator enrolls a new one. It needs Docker on the server's host: who has that already
# controls the machine, so it opens nothing new from the network. The reset is written to the
# audit trail (action RESET_SECOND_FACTOR, no actor, details.source = host).
# Runbook: docs/runbooks/second-factor.md

param(
    [Parameter(Mandatory = $true)][string]$Username
)

$ErrorActionPreference = "Stop"

# :'username' is quoted by psql: the value cannot become SQL. One statement = one transaction.
$sql = @'
WITH account AS (
    SELECT id, username FROM auth.users WHERE username = :'username' AND NOT deleted
), removed AS (
    DELETE FROM auth.second_factors f USING account a WHERE f.account_id = a.id RETURNING a.id
), audited AS (
    INSERT INTO audit.audit_event (id, occurred_at, action, target_type, target_id, outcome, details)
    SELECT gen_random_uuid(), now(), 'RESET_SECOND_FACTOR', 'ACCOUNT', id::text, 'SUCCESS', '{"source": "host"}'::jsonb
    FROM removed
    RETURNING 1
)
SELECT CASE
    WHEN NOT EXISTS (SELECT 1 FROM account) THEN 'NO_ACCOUNT'
    WHEN EXISTS (SELECT 1 FROM audited) THEN 'RESET'
    ELSE 'NOT_ENROLLED'
END;
'@

$answer = Read-Host "Remove the second factor of ${Username}? Type the username again to confirm"
if ($answer -ne $Username) {
    Write-Host "Nothing changed."
    return
}

# As the container's superuser, whose name is in the container environment
$result = $sql | docker exec -i -e "RESET_USERNAME=$Username" unijourney-postgres sh -c `
    'psql -X -q -A -t -v ON_ERROR_STOP=1 -v username="$RESET_USERNAME" -U "$(cat "$POSTGRES_USER_FILE")" -d "$POSTGRES_DB"'
if ($LASTEXITCODE -ne 0) {
    throw "The reset failed (exit code $LASTEXITCODE): nothing changed."
}
switch (($result | Out-String).Trim()) {
    "RESET"        { Write-Host "✅ Second factor removed. Sign in with the password and set up a new one now." }
    "NOT_ENROLLED" { Write-Host "$Username has no second factor: sign in with the password and set it up." }
    "NO_ACCOUNT"   { throw "No active account with the username $Username." }
    default        { throw "Unexpected answer: $result" }
}
