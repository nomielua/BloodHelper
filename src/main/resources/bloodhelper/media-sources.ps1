# Shared GSMTC application selection. This library has no side effects or player controls.
function Select-MediaSession($Manager, [string]$PreferredSource) {
    $current = $Manager.GetCurrentSession()
    if ($PreferredSource) {
        if ($null -ne $current -and [string]$current.SourceAppUserModelId -ceq $PreferredSource) { return $current }
        foreach ($candidate in $Manager.GetSessions()) {
            if ([string]$candidate.SourceAppUserModelId -ceq $PreferredSource) { return $candidate }
        }
        # A pinned application being closed must not redirect controls to a different player.
        return $null
    }

    if (Test-MediaPlaying $current) { return $current }
    $fallback = $current
    foreach ($candidate in $Manager.GetSessions()) {
        if (Test-MediaPlaying $candidate) { return $candidate }
        if ($null -eq $fallback) { $fallback = $candidate }
    }
    return $fallback
}

function Test-MediaPlaying($Session) {
    try { return $null -ne $Session -and [string]$Session.GetPlaybackInfo().PlaybackStatus -ceq 'Playing' }
    catch { return $false }
}

function Get-MediaSourcesPacket($Manager, $Selected) {
    $apps = @(); $seen = New-Object 'System.Collections.Generic.HashSet[string]' ([StringComparer]::Ordinal)
    foreach ($candidate in $Manager.GetSessions()) {
        if ($apps.Count -ge 64) { break }
        try {
            $id = [string]$candidate.SourceAppUserModelId
            if ($id.Length -eq 0 -or $id.Length -gt 512 -or $id -match '[\x00-\x1f\x7f]' -or -not $seen.Add($id)) { continue }
            $apps += @{ id = $id; playing = (Test-MediaPlaying $candidate) }
        } catch {}
    }
    $active = ''
    if ($null -ne $Selected) { $active = [string]$Selected.SourceAppUserModelId }
    return @{ kind = 'sources'; apps = @($apps); activeId = $active }
}
