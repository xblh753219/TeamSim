# Run with Windows PowerShell 5.1.
$ErrorActionPreference = 'Stop'
$recognizer = $null
$synth = $null
try {
    Add-Type -AssemblyName System.Speech
    $synth = New-Object System.Speech.Synthesis.SpeechSynthesizer
    $synth.SelectVoiceByHints([System.Speech.Synthesis.VoiceGender]::NotSet,
        [System.Speech.Synthesis.VoiceAge]::NotSet, 0, [cultureinfo]'zh-CN')
    $synth.SetOutputToDefaultAudioDevice()
    $synth.Speak('语音检查。请在提示后说一句会议发言。')
    $recognizer = New-Object System.Speech.Recognition.SpeechRecognitionEngine([cultureinfo]'zh-CN')
    $recognizer.LoadGrammar((New-Object System.Speech.Recognition.DictationGrammar))
    $recognizer.SetInputToDefaultAudioDevice()
    Write-Host '现在请说一句话，例如「我建议先做留言」。等待开口的时间为 6 秒。'
    $result = $recognizer.Recognize([TimeSpan]::FromSeconds(6))
    if ($null -eq $result) { throw '未识别到发言，请检查默认麦克风并重试。' }
    Write-Host "识别文字：$($result.Text)"
    $synth.Speak("收到。您说的是，$($result.Text)")
    Write-Host '请核对文字并确认听到了回读。'
} catch {
    Write-Host "语音检查未通过：$($_.Exception.Message)"
    exit 1
} finally {
    if ($recognizer) { $recognizer.Dispose() }
    if ($synth) { $synth.Dispose() }
}
