using System.Buffers.Binary;
using System.Net.Sockets;

namespace FrostWar;

internal sealed record Endpoint(string Host,int Port)
{
    internal string Address => (Host.Contains(':')?"["+Host+"]":Host)+":"+Port;
    internal static Endpoint Parse(string input)
    {
        const string hint="Введите IP или домен сервера. Пример — play.example.org:25565";
        var s=input.Trim();
        Require(s.Length is >0 and <=255 && !s.Any(char.IsWhiteSpace),hint);
        string name=s,port="25565";
        if(s.StartsWith('['))
        {
            int end=s.IndexOf(']');
            Require(end>1 && (end==s.Length-1||s[end+1]==':'),hint);
            name=s[1..end];
            Require(name.Contains(':'),hint);
            if(end<s.Length-1)port=s[(end+2)..];
        }
        else if(s.Count(c=>c==':')==1)
        {
            name=s[..s.IndexOf(':')];port=s[(s.IndexOf(':')+1)..];
        }
        if(IPAddress.TryParse(name,out var ip))
        {
            Require((ip.AddressFamily==AddressFamily.InterNetworkV6 || name==ip.ToString()) &&
                !name.Contains('%') && !ip.Equals(IPAddress.Any) && !ip.Equals(IPAddress.IPv6Any),hint);
            name=ip.ToString();
        }
        else
        {
            Require(!name.All(c=>c=='.'||char.IsAsciiDigit(c)),hint);
            try{name=new System.Globalization.IdnMapping{UseStd3AsciiRules=true}.GetAscii(name).ToLowerInvariant();}
            catch(ArgumentException){throw new InvalidDataException(hint);}
            Require(Uri.CheckHostName(name)==UriHostNameType.Dns && name.Length<=247,hint);
        }
        Require(int.TryParse(port,out int number) && port.All(char.IsAsciiDigit) && number is >0 and <=65535,hint);
        return new(name,number);
    }

    static void WriteVar(Stream s,int n)
    {
        while(n>127){s.WriteByte((byte)(n|128));n>>=7;}
        s.WriteByte((byte)n);
    }
    static async Task<int> ReadVar(Stream stream,CancellationToken token)
    {
        int n=0;
        var b=new byte[1];
        for(int i=0;i<5;i++)
        {
            await stream.ReadExactlyAsync(b,token);
            n|=(b[0]&127)<<(7*i);
            if(b[0]<128)return n;
        }
        throw new InvalidDataException();
    }

    internal async Task<(int Online,int Capacity)> Ping(CancellationToken token)
    {
        using var limit=CancellationTokenSource.CreateLinkedTokenSource(token);
        limit.CancelAfter(TimeSpan.FromSeconds(4));
        using var client=new TcpClient();
        await client.ConnectAsync(Host,Port,limit.Token);
        using var io=client.GetStream();
        using var data=new MemoryStream();
        data.WriteByte(0);WriteVar(data,767);
        byte[] host=Encoding.UTF8.GetBytes(Host);
        WriteVar(data,host.Length);data.Write(host);
        data.WriteByte((byte)(Port>>8));data.WriteByte((byte)Port);data.WriteByte(1);
        using var request=new MemoryStream();
        WriteVar(request,(int)data.Length);request.Write(data.ToArray());request.Write([1,0]);
        await io.WriteAsync(request.ToArray(),limit.Token);
        int packet=await ReadVar(io,limit.Token);
        Require(packet is >1 and <=1_048_576 && await ReadVar(io,limit.Token)==0,"Неверный ответ сервера.");
        int length=await ReadVar(io,limit.Token);
        Require(length>0 && length<packet,"Слишком большой ответ.");
        var response=new byte[length];
        await io.ReadExactlyAsync(response,limit.Token);
        using var document=JsonDocument.Parse(response);
        var players=document.RootElement.GetProperty("players");
        int online=players.GetProperty("online").GetInt32(), max=players.GetProperty("max").GetInt32();
        Require(online>=0 && max>=0,"Некорректный счётчик.");
        return (online,max);
    }
}

// servers.dat is big-endian, uncompressed NBT. Keep the opaque bytes of unrelated
// entries, including any data or modified UTF-8 extensions written by the game.
internal sealed class ServerBook(byte[] bytes)
{
    int cursor;
    byte Byte()=>Take(1)[0];
    ReadOnlySpan<byte> Take(int size)
    {
        Require(size>=0 && size<=bytes.Length-cursor,"Повреждён список серверов. Файл оставлен без изменений.");
        cursor+=size;
        return bytes.AsSpan(cursor-size,size);
    }
    int Count()
    {
        int n=BinaryPrimitives.ReadInt32BigEndian(Take(4));
        Require(n>=0 && n<=bytes.Length,"Неверная длина в списке серверов.");
        return n;
    }
    string Text()=>Encoding.UTF8.GetString(Take(BinaryPrimitives.ReadUInt16BigEndian(Take(2))));
    void Skip(int tag,int depth)
    {
        Require(depth<32,"Слишком глубокий NBT.");
        switch(tag)
        {
            case 1:Take(1);return;
            case 2:Take(2);return;
            case 3:case 5:Take(4);return;
            case 4:case 6:Take(8);return;
            case 7:Take(Count());return;
            case 8:Text();return;
            case 9:
                int element=Byte(),size=Count();
                for(int i=0;i<size;i++)Skip(element,depth+1);
                return;
            case 10:
                for(int t=Byte();t!=0;t=Byte()){Text();Skip(t,depth+1);}
                return;
            case 11:Take(Count()*4);return;
            case 12:Take(Count()*8);return;
            default:throw new InvalidDataException("Неизвестный формат списка серверов.");
        }
    }
    static void WriteText(Stream s,string text)
    {
        byte[] data=Encoding.UTF8.GetBytes(text);
        s.WriteByte((byte)(data.Length>>8));s.WriteByte((byte)data.Length);s.Write(data);
    }
    static byte[] Entry(string address)
    {
        using var s=new MemoryStream();
        s.WriteByte(8);WriteText(s,"name");WriteText(s,Product);
        s.WriteByte(8);WriteText(s,"ip");WriteText(s,address);
        s.WriteByte(1);WriteText(s,"hidden");s.WriteByte(0);
        s.WriteByte(0);return s.ToArray();
    }
    internal byte[] Edit(string address,string? previous)
    {
        List<byte[]> entries=[];
        bool present=false;
        if(bytes.Length>0)
        {
            Require(Byte()==10 && Text()=="" && Byte()==9 && Text()=="servers","Неизвестный формат servers.dat.");
            int kind=Byte(),size=Count();
            Require((kind==10 || size==0 && kind==0) && size<10000,"Неверный список серверов.");
            for(int i=0;i<size;i++)
            {
                int start=cursor;
                string name="",ip="";bool hidden=false;
                for(int type=Byte();type!=0;type=Byte())
                {
                    var key=Text();
                    if(type==8 && key=="ip")ip=Text();
                    else if(type==8 && key=="name")name=Text();
                    else if(type==1 && key=="hidden")hidden=Byte()!=0;
                    else Skip(type,0);
                }
                bool target=ip.Equals(address,StringComparison.OrdinalIgnoreCase);
                if(target && !hidden)present=true;
                if(target && hidden)continue;
                if(!target && name==Product && ip==previous)continue;
                entries.Add(bytes[start..cursor]);
            }
            Require(Byte()==0 && cursor==bytes.Length,"Неожиданные данные servers.dat. Исходный файл сохранён.");
        }
        if(!present)entries.Insert(0,Entry(address));
        using var s=new MemoryStream();
        s.Write([10,0,0,9]);WriteText(s,"servers");s.WriteByte(10);
        Span<byte> count=stackalloc byte[4];
        BinaryPrimitives.WriteInt32BigEndian(count,entries.Count);s.Write(count);
        foreach(var entry in entries)s.Write(entry);
        s.WriteByte(0);return s.ToArray();
    }
    internal static void Set(string root,string game,Endpoint endpoint)
    {
        string filename=At(game,"servers.dat");
        string record=At(root,"last-server.txt");
        string? prior=File.Exists(record)?File.ReadAllText(record):null;
        Require(!File.Exists(filename)||new FileInfo(filename).Length<=16_777_216,"Слишком большой servers.dat.");
        byte[] before=File.Exists(filename)?File.ReadAllBytes(filename):[];
        var after=new ServerBook(before).Edit(endpoint.Address,prior);
        if(!after.AsSpan().SequenceEqual(before))
        {
            if(before.Length>0)Atomic(At(root,"servers.dat.bak"),s=>s.Write(before));
            Atomic(filename,s=>s.Write(after));
        }
        Atomic(record,s=>s.Write(Encoding.UTF8.GetBytes(endpoint.Address)));
    }
}
