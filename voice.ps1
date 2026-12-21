param([ValidateSet('listen','speak')] [string]$Mode)
$ErrorActionPreference = 'Stop'
[Console]::OutputEncoding = New-Object Text.UTF8Encoding($false)
[Console]::InputEncoding = New-Object Text.UTF8Encoding($false)
$device = $null
try {
    Add-Type -AssemblyName System.Speech
    if ($Mode -eq 'listen') {
        $device = New-Object System.Speech.Recognition.SpeechRecognitionEngine([cultureinfo]'zh-CN')
        $device.LoadGrammar((New-Object System.Speech.Recognition.DictationGrammar))
        $device.SetInputToDefaultAudioDevice()
        $result = $device.Recognize([TimeSpan]::FromSeconds(8))
        if ($null -eq $result) { throw '未识别到发言，请检查麦克风并重试。' }
        [Console]::WriteLine($result.Text)
    } else {
        $device = New-Object System.Speech.Synthesis.SpeechSynthesizer
        $device.SelectVoiceByHints([System.Speech.Synthesis.VoiceGender]::NotSet,
            [System.Speech.Synthesis.VoiceAge]::NotSet, 0, [cultureinfo]'zh-CN')
        $device.SetOutputToDefaultAudioDevice()
        $device.Speak([Console]::In.ReadToEnd())
    }
} catch {
    [Console]::WriteLine("语音服务失败：$($_.Exception.Message)")
    exit 1
} finally {
    if ($device) { $device.Dispose() }
}
