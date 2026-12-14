' Inventy Stamp - inicia o SERVIDOR WEB DE DEMANDAS, sem abrir janela.
'
' Coloque na mesma pasta: inventy-stamp.jar, config.properties (so com as
' chaves web.*) e este arquivo. As mensagens do servidor ficam no arquivo
' servidor-web.log, nesta mesma pasta. Para parar, use parar-web.bat.
' Este script nao abre nem altera o app desktop.
Dim objShell, pasta
Set objShell = WScript.CreateObject("WScript.Shell")
pasta = CreateObject("Scripting.FileSystemObject").GetParentFolderName(WScript.ScriptFullName)
objShell.CurrentDirectory = pasta
objShell.Run "cmd /c java -Dstdout.encoding=UTF-8 -Dinventy.config=""" & pasta & "\config.properties"" -cp ""inventy-stamp.jar"" com.inventystamp.web.ServidorWeb >> ""servidor-web.log"" 2>&1", 0, False
Set objShell = Nothing
