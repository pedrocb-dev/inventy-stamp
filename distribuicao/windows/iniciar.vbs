' Inicia o Inventy Stamp sem abrir janela de terminal.
' Se o JavaFX SDK antigo estiver instalado, usa ele (como nas versoes anteriores);
' se nao, usa o JavaFX que ja vem dentro do inventy-stamp.jar.
Dim objShell, fso, pasta, sdk, comando
Set objShell = WScript.CreateObject("WScript.Shell")
Set fso = CreateObject("Scripting.FileSystemObject")
pasta = fso.GetParentFolderName(WScript.ScriptFullName)
objShell.CurrentDirectory = pasta

sdk = "C:\javafx-sdk\javafx-sdk-21.0.11\lib"
If fso.FolderExists(sdk) Then
    comando = "cmd /c java --module-path """ & sdk & """ --add-modules javafx.controls,javafx.fxml -jar ""inventy-stamp.jar"""
Else
    comando = "cmd /c java -jar ""inventy-stamp.jar"""
End If

objShell.Run comando, 0, False
Set fso = Nothing
Set objShell = Nothing
